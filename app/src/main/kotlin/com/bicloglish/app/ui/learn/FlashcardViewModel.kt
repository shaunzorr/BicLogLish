package com.bicloglish.app.ui.learn

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.data.MemoryHookRepository
import com.bicloglish.app.data.StudyRepository
import com.bicloglish.app.game.AnswerRecorder
import com.bicloglish.app.game.ConfusionTracker
import com.bicloglish.app.game.GameRepository
import com.bicloglish.app.ui.navigation.Routes
import com.bicloglish.core.game.PlayerProfile
import com.bicloglish.core.game.SessionRun
import com.bicloglish.core.learn.AnswerCheck
import com.bicloglish.core.learn.AnswerMode
import com.bicloglish.core.learn.AnswerVerdict
import com.bicloglish.core.learn.FlashcardDirection
import com.bicloglish.core.learn.PracticeDeck
import com.bicloglish.core.learn.PracticeOrder
import com.bicloglish.core.model.Categories
import com.bicloglish.core.model.Category
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.model.UsageExample
import com.bicloglish.core.morphology.WordBreakdown
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.PracticeLadder
import com.bicloglish.core.study.ReviewState
import com.bicloglish.core.study.StepOutcome
import com.bicloglish.core.study.StudySitting
import com.bicloglish.core.study.StudyStep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Which words a practice round draws from. */
enum class PracticePool(val label: String) {
    LEARNING("Words I'm learning"),
    TROUBLING("Words I keep missing"),
    SAVED("My saved words"),
    TOPIC("Dictionary by topic"),
}

/** Practice choices. [category] == null means every topic; [limit] == null means every card. */
data class DeckOptions(
    val direction: FlashcardDirection = FlashcardDirection.ENGLISH_TO_BIKOL,
    val pool: PracticePool = PracticePool.LEARNING,
    val category: Category? = null,
    val order: PracticeOrder = PracticeOrder.HARDEST_FIRST,
    val limit: Int? = 20,
    val answerMode: AnswerMode = AnswerMode.TYPE,
)

data class FlashcardUiState(
    val options: DeckOptions = DeckOptions(),
    val session: StudyRound? = null,
    val results: SessionRun? = null,
)

/**
 * Free practice. It climbs the same ladder as reviews (study, pick from four, type, sentence), each word
 * starting from how much trouble it has given you ([PracticeLadder]), but nothing here touches the review
 * schedule: answers count toward the daily goal, streak and XP only. Misses, difficulty and intervals are
 * left exactly as they were.
 */
class FlashcardViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: DictionaryRepository,
    private val study: StudyRepository,
    private val recorder: AnswerRecorder,
    private val game: GameRepository,
    private val confusionTracker: ConfusionTracker,
    private val hookRepository: MemoryHookRepository,
) : ViewModel() {

    val run: StateFlow<SessionRun?> = game.run

    val profile: StateFlow<PlayerProfile?> = game.profile

    /** Review states (read only here), for the rescue card's miss count. */
    val states: StateFlow<Map<String, ReviewState>?> = study.states

    private val _uiState = MutableStateFlow(FlashcardUiState())
    val uiState: StateFlow<FlashcardUiState> = _uiState.asStateFlow()

    val availableCategories: StateFlow<List<Category>> = repository.snapshot.map { snapshot ->
        val used = snapshot.entries.map { it.categoryKey }.toSet()
        Categories.all.filter { it.key in used }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** How many words each language's review deck holds. */
    val learningCounts: StateFlow<Map<Deck, Int>> = combine(repository.snapshot, study.states.filterNotNull(), study.choices) { snapshot, states, choices ->
        Deck.entries.associateWith { PracticeDeck.learning(snapshot.studied(it, choices), states, it).size }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** How many words in each deck you keep missing. */
    val troublingCounts: StateFlow<Map<Deck, Int>> = combine(repository.snapshot, study.states.filterNotNull(), study.choices) { snapshot, states, choices ->
        Deck.entries.associateWith { PracticeDeck.troubling(PracticeDeck.learning(snapshot.studied(it, choices), states, it)).size }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Your memory hooks for the practised language, by entry id. */
    val hooks: StateFlow<Map<String, String>> = combine(_uiState, hookRepository.hooks) { state, all ->
        val prefix = "${state.options.direction.deck.code}:"
        all.orEmpty().filterKeys { it.startsWith(prefix) }.mapKeys { it.key.removePrefix(prefix) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Guards against double taps while an answer is being recorded. */
    private var answering = false

    /** A typed answer is being marked. */
    private var checking = false

    private var choicePool: List<Entry> = emptyList()

    private val direction: FlashcardDirection get() = _uiState.value.options.direction
    private val deck: Deck get() = direction.deck

    init {
        // Opened from a review screen: practise that language's whole deck straight away.
        savedStateHandle.get<String>(Routes.ARG_DECK)?.let(Deck::fromCode)?.let { deck ->
            viewModelScope.launch {
                val settings = study.settings(deck).first()
                updateOptions { DeckOptions(direction = settings.direction, pool = PracticePool.LEARNING, answerMode = settings.answerMode) }
                start()
            }
        }
    }

    fun updateOptions(transform: (DeckOptions) -> DeckOptions) {
        _uiState.update { it.copy(options = transform(it.options)) }
    }

    fun start() {
        viewModelScope.launch {
            val options = _uiState.value.options
            val deck = options.direction.deck
            val snapshot = repository.snapshot.first { it.isLoaded }
            val states = study.loadedStates()
            val usable = { e: Entry -> e.text(options.direction.prompt).isNotBlank() && e.text(options.direction.answer).isNotBlank() }
            val studied = snapshot.studied(deck, study.loadedChoices())
            val learning = { PracticeDeck.learning(studied, states, deck).filter { usable(it.first) } }
            val cards = when (options.pool) {
                PracticePool.LEARNING -> PracticeDeck.select(learning(), options.order, options.limit)
                PracticePool.TROUBLING -> PracticeDeck.select(PracticeDeck.troubling(learning()), PracticeOrder.HARDEST_FIRST, options.limit)
                PracticePool.SAVED -> {
                    val favorites = repository.favoriteIds.first()
                    snapshot.entries.filter { it.id in favorites && usable(it) }.limited(options.limit)
                }
                PracticePool.TOPIC -> snapshot.entries
                    .filter { (options.category == null || it.categoryKey == options.category.key) && usable(it) }
                    .limited(options.limit)
            }
            choicePool = StudyRounds.choicePool(studied.values.toList(), states, deck, options.direction.answer)
            val sitting = StudySitting.start(cards, emptyList(), states, deck, PracticeLadder::firstStep) {
                StudyRounds.canUseSentence(it, deck.language, snapshot.sentences)
            }
            game.startRun(deck, practice = true)
            viewModelScope.launch { confusionTracker.warmUp(deck.language) }
            _uiState.update { it.copy(session = prepare(sitting), results = null) }
        }
    }

    /** Sentences for the study card. */
    fun sentences(entry: Entry): List<UsageExample> = repository.snapshot.value.sentences.of(entry, deck.language)

    /** How the words on a card are built (the practised language's first). */
    fun breakdowns(entry: Entry): List<WordBreakdown> {
        val snapshot = repository.snapshot.value
        val other = if (deck.language == Language.TAGALOG) Language.BIKOL else Language.TAGALOG
        return snapshot.breakdowns.of(entry, deck.language) + snapshot.breakdowns.of(entry, other)
    }

    fun saveHook(entryId: String, hook: String) {
        viewModelScope.launch { hookRepository.set(deck, entryId, hook) }
    }

    /** Studied a word: on to recognising it. */
    fun studied(entryId: String) {
        // A second quick tap must not skip the next card.
        val card = _uiState.value.session?.sitting?.current ?: return
        if (card.entry.id == entryId && (card.step == StudyStep.MEET || card.step == StudyStep.RESCUE)) advance(StepOutcome.SEEN)
    }

    fun pick(index: Int) = updateSession { s -> if (s.picked != null || s.choice == null) s else s.copy(picked = index) }

    fun continueAfterChoice() {
        val s = _uiState.value.session ?: return
        val choice = s.choice ?: return
        val picked = s.picked ?: return
        advance(if (picked == choice.correct) StepOutcome.CORRECT else StepOutcome.WRONG)
    }

    fun reveal() = updateSession { it.copy(revealed = true) }

    fun onTypedChange(text: String) = updateSession { if (it.revealed) it else it.copy(typed = text) }

    /** Marks the typed answer and reveals the card; a wrong answer that is another real word is noted. */
    fun checkTyped() {
        val s = _uiState.value.session ?: return
        val entry = s.current ?: return
        if (s.revealed || checking) return
        checking = true
        viewModelScope.launch {
            val answer = direction.answer
            val marked = confusionTracker.mark(
                deck, entry, s.typed, StudyRounds.expectedAnswer(s, entry, answer, deck.language),
                StudyRounds.answerLanguage(s, answer, deck.language),
            )
            updateSession { cur ->
                // Only if still on the same exercise.
                if (cur.revealed || cur.sitting.answered != s.sitting.answered) cur
                else cur.copy(revealed = true, check = marked.check, confusedWith = marked.confusedWith)
            }
            checking = false
        }
    }

    /** Shows the hint (your hook, first letter, length). */
    fun hint() = updateSession { if (it.revealed) it else it.copy(hinted = true) }

    /** "I don't know": reveal and count as wrong. */
    fun giveUp() = updateSession { s ->
        if (s.revealed) s else s.copy(revealed = true, check = AnswerCheck(AnswerVerdict.WRONG, s.typed, null))
    }

    fun markKnown() = answer(known = true)

    fun markAgain() = answer(known = false)

    /**
     * A recall or sentence answer: counts toward the language's daily goal and streak and earns (half) XP,
     * but never touches the review schedule. Then up or down the ladder.
     */
    private fun answer(known: Boolean) {
        val session = _uiState.value.session ?: return
        if (session.current == null || answering || !session.revealed || session.step?.isGraded != true) return
        answering = true
        val typed = session.check?.verdict
        viewModelScope.launch {
            recorder.practice(deck, known, typed)
            advance(if (known) StepOutcome.CORRECT else StepOutcome.WRONG)
            answering = false
        }
    }

    fun endSession() {
        if (_uiState.value.results == null) game.abandonRun()
        _uiState.update { it.copy(session = null, results = null) }
    }

    /** Takes a word out of this deck for good (the word list can bring it back). */
    fun skipWord(entryId: String) {
        viewModelScope.launch { study.setStudied(deck, entryId, study = false) }
        val session = _uiState.value.session ?: return
        show(session.sitting.without(entryId))
    }

    private fun advance(outcome: StepOutcome) {
        val session = _uiState.value.session ?: return
        show(session.sitting.advance(outcome))
    }

    private fun show(next: StudySitting) {
        _uiState.update { it.copy(session = prepare(next)) }
        if (next.isFinished && next.total > 0) {
            viewModelScope.launch {
                val results = game.finishRun()
                _uiState.update { it.copy(results = results) }
            }
        }
    }

    private fun prepare(sitting: StudySitting): StudyRound = StudyRounds.prepare(sitting, direction.answer, deck.language, choicePool, repository.snapshot.value.sentences)

    private fun updateSession(transform: (StudyRound) -> StudyRound) {
        _uiState.update { state -> state.copy(session = state.session?.let(transform)) }
    }

    private fun List<Entry>.limited(limit: Int?): List<Entry> =
        shuffled().let { if (limit == null || limit <= 0) it else it.take(limit) }
}
