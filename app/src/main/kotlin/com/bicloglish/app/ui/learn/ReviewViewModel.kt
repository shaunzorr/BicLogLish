package com.bicloglish.app.ui.learn

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.data.MemoryHookRepository
import com.bicloglish.app.data.StudyRepository
import com.bicloglish.app.data.StudySettings
import com.bicloglish.app.game.AnswerRecorder
import com.bicloglish.app.game.ConfusionTracker
import com.bicloglish.app.game.GameRepository
import com.bicloglish.app.ui.navigation.Routes
import com.bicloglish.core.game.PlayerProfile
import com.bicloglish.core.game.SessionRun
import com.bicloglish.core.learn.AnswerCheck
import com.bicloglish.core.learn.AnswerVerdict
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.model.UsageExample
import com.bicloglish.core.morphology.WordBreakdown
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.Grade
import com.bicloglish.core.study.NewCardPicker
import com.bicloglish.core.study.ReviewQueue
import com.bicloglish.core.study.ReviewState
import com.bicloglish.core.study.StepOutcome
import com.bicloglish.core.study.TroublePolicy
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
import java.time.LocalDate

data class ReviewUiState(
    val loading: Boolean = true,
    val session: StudyRound? = null,
    val dueCount: Int = 0,
    val newCount: Int = 0,
    /** Words in this deck you keep missing. */
    val troublingCount: Int = 0,
    /** Final tallies once the queue is empty, for the results screen. */
    val results: SessionRun? = null,
)

class ReviewViewModel(
    savedStateHandle: SavedStateHandle,
    private val dictionary: DictionaryRepository,
    private val study: StudyRepository,
    private val recorder: AnswerRecorder,
    private val game: GameRepository,
    private val hookRepository: MemoryHookRepository,
    private val confusionTracker: ConfusionTracker,
) : ViewModel() {

    val deck: Deck = savedStateHandle.get<String>(Routes.ARG_DECK)?.let(Deck::fromCode) ?: Deck.BIKOL

    private val _uiState = MutableStateFlow(ReviewUiState())
    val uiState: StateFlow<ReviewUiState> = _uiState.asStateFlow()

    val settings: StateFlow<StudySettings> =
        study.settings(deck).stateIn(viewModelScope, SharingStarted.Eagerly, StudySettings.defaultFor(deck))

    /** Review states, for showing the interval each grade would give. */
    val states: StateFlow<Map<String, ReviewState>?> = study.states

    /** Your memory hooks for this deck, by entry id. */
    val hooks: StateFlow<Map<String, String>> = hookRepository.hooks.filterNotNull().map { all ->
        val prefix = "${deck.code}:"
        all.filterKeys { it.startsWith(prefix) }.mapKeys { it.key.removePrefix(prefix) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val today: Long get() = LocalDate.now().toEpochDay()

    /** The sitting's combo and tallies. */
    val run: StateFlow<SessionRun?> = game.run

    val profile: StateFlow<PlayerProfile?> = game.profile

    /** Words already in this language's review deck (available for free practice). */
    val learningCount: StateFlow<Int> = combine(dictionary.snapshot, study.states.filterNotNull(), study.choices) { snapshot, states, choices ->
        val ids = snapshot.studied(deck, choices)
        states.values.count { it.deck == deck && it.entryId in ids }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** Guards against double taps while an answer is being recorded. */
    private var answering = false

    /** A typed answer is being marked. */
    private var checking = false

    /** Words the four choices are drawn from: this deck's core words and the words you're learning. */
    private var choicePool: List<Entry> = emptyList()

    init {
        refreshPlan()
    }

    fun refreshPlan() {
        viewModelScope.launch {
            val plan = buildPlan(study.settings(deck).first())
            val studied = dictionary.snapshot.first { it.isLoaded }.studied(deck, study.loadedChoices())
            val troubling = study.loadedStates().values.count { it.deck == deck && it.entryId in studied && TroublePolicy.isTroubling(it) }
            _uiState.update {
                it.copy(loading = false, dueCount = plan.due.size, newCount = plan.new.size, troublingCount = troubling)
            }
        }
    }

    fun start() {
        viewModelScope.launch {
            val settings = study.settings(deck).first()
            val plan = buildPlan(settings)
            val states = study.loadedStates()
            val snapshot = dictionary.snapshot.first { it.isLoaded }
            choicePool = StudyRounds.choicePool(snapshot.studied(deck, study.loadedChoices()).values.toList(), states, deck, settings.direction.answer)
            val sitting = StudySitting.start(plan.due, plan.new, states, deck) { StudyRounds.canUseSentence(it, deck.language, snapshot.sentences) }
            game.startRun(deck, practice = false)
            viewModelScope.launch { confusionTracker.warmUp(deck.language) }
            _uiState.update { it.copy(session = prepare(sitting), results = null) }
        }
    }

    /** Sentences for the study card. */
    fun sentences(entry: Entry): List<UsageExample> = dictionary.snapshot.value.sentences.of(entry, deck.language)

    /** How the words on a card are built (both languages, the deck's first). */
    fun breakdowns(entry: Entry): List<WordBreakdown> {
        val snapshot = dictionary.snapshot.value
        val other = if (deck.language == Language.TAGALOG) Language.BIKOL else Language.TAGALOG
        return snapshot.breakdowns.of(entry, deck.language) + snapshot.breakdowns.of(entry, other)
    }

    fun saveHook(entryId: String, hook: String) {
        viewModelScope.launch { hookRepository.set(deck, entryId, hook) }
    }

    /** Studied a new or rescued word: on to recognising it. */
    fun studied(entryId: String) {
        // A second quick tap must not skip the next card.
        val card = _uiState.value.session?.sitting?.current ?: return
        if (card.entry.id == entryId && (card.step == StudyStep.MEET || card.step == StudyStep.RESCUE)) advance(StepOutcome.SEEN)
    }

    /** Taps one of the four choices; the screen shows the result, then calls [continueAfterChoice]. */
    fun pick(index: Int) = updateSession { s -> if (s.picked != null || s.choice == null) s else s.copy(picked = index) }

    fun continueAfterChoice() {
        val s = _uiState.value.session ?: return
        val choice = s.choice ?: return
        val picked = s.picked ?: return
        advance(if (picked == choice.correct) StepOutcome.CORRECT else StepOutcome.WRONG)
    }

    fun reveal() = updateSession { it.copy(revealed = true) }

    fun onTypedChange(text: String) = updateSession { if (it.revealed) it else it.copy(typed = text) }

    /** Marks the typed answer and reveals the card. */
    fun checkTyped() {
        val s = _uiState.value.session ?: return
        val entry = s.current ?: return
        if (s.revealed || checking) return
        checking = true
        viewModelScope.launch {
            val answer = settings.value.direction.answer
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

    /** Grades a recall or sentence step: recorded on the schedule, then up or down the ladder. */
    fun grade(grade: Grade) {
        val session = _uiState.value.session ?: return
        val entry = session.current ?: return
        if (answering || !session.revealed || session.step?.isGraded != true) return
        // Helped or unanswered recalls can't be graded as known.
        val fair = when {
            session.gaveUp -> Grade.AGAIN
            session.hinted && grade > Grade.HARD -> Grade.HARD
            else -> grade
        }
        answering = true
        viewModelScope.launch {
            recorder.review(deck, entry.id, fair, session.check?.verdict, session.sitting.isFirstGradeOfNew(entry.id))
            advance(if (fair == Grade.AGAIN) StepOutcome.WRONG else StepOutcome.CORRECT)
            answering = false
        }
    }

    fun endSession() {
        if (_uiState.value.results == null) game.abandonRun()
        _uiState.update { it.copy(session = null, results = null) }
        refreshPlan()
    }

    fun updateSettings(transform: (StudySettings) -> StudySettings) {
        viewModelScope.launch {
            study.updateSettings(deck, transform)
            refreshPlan()
        }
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
        if (next.isFinished) {
            viewModelScope.launch {
                val results = game.finishRun()
                _uiState.update { it.copy(results = results) }
            }
        }
    }

    private fun prepare(sitting: StudySitting): StudyRound =
        StudyRounds.prepare(sitting, settings.value.direction.answer, deck.language, choicePool, dictionary.snapshot.value.sentences)

    private suspend fun buildPlan(settings: StudySettings): ReviewQueue.Plan {
        val snapshot = dictionary.snapshot.first { it.isLoaded }
        val states = study.loadedStates()
        val favorites = dictionary.favoriteIds.first()
        val byId = snapshot.studied(deck, study.loadedChoices())
        val candidates = NewCardPicker.candidates(byId.values.toList(), favorites, settings.source, deck) { e ->
            e.text(settings.direction.prompt).isNotBlank() && e.text(settings.direction.answer).isNotBlank()
        }
        return ReviewQueue.plan(deck, byId, states, candidates, today, settings.newPerDay)
    }

    private fun updateSession(transform: (StudyRound) -> StudyRound) {
        _uiState.update { s -> s.copy(session = s.session?.let(transform)) }
    }
}
