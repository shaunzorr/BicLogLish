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
import com.bicloglish.core.learn.AnswerChecker
import com.bicloglish.core.learn.AnswerVerdict
import com.bicloglish.core.learn.Choice
import com.bicloglish.core.learn.ChoiceBuilder
import com.bicloglish.core.learn.Cloze
import com.bicloglish.core.learn.ClozeBuilder
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.morphology.WordBreakdown
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.Grade
import com.bicloglish.core.study.NewCardPicker
import com.bicloglish.core.study.ReviewQueue
import com.bicloglish.core.study.ReviewState
import com.bicloglish.core.study.StepOutcome
import com.bicloglish.core.study.StrugglePolicy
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

/**
 * One review sitting: the [StudySitting] ladder plus what the current exercise needs (typed answer,
 * the four choices, the sentence with a blank).
 */
data class ReviewSession(
    val sitting: StudySitting,
    val revealed: Boolean = false,
    /** Typing: what's in the answer box, and the mark once checked. */
    val typed: String = "",
    val check: AnswerCheck? = null,
    /** Pick-from-four: the options, and which one was tapped. */
    val choice: Choice? = null,
    val picked: Int? = null,
    /** Fill-in-the-sentence: the sentence with the word blanked out. */
    val cloze: Cloze? = null,
    /** The other real word you typed instead (recorded as a confused pair). */
    val confusedWith: Entry? = null,
) {
    val current: Entry? get() = sitting.current?.entry
    val step: StudyStep? get() = sitting.current?.step
    val isFinished: Boolean get() = sitting.isFinished
    val total: Int get() = sitting.total
    /** Words not yet recalled correctly this sitting. */
    val remaining: Int get() = sitting.total - sitting.done.size
    val newIds: Set<String> get() = sitting.newIds
}

data class ReviewUiState(
    val loading: Boolean = true,
    val session: ReviewSession? = null,
    val dueCount: Int = 0,
    val newCount: Int = 0,
    /** Words in this deck you keep missing. */
    val strugglingCount: Int = 0,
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
    val learningCount: StateFlow<Int> = combine(dictionary.snapshot, study.states.filterNotNull()) { snapshot, states ->
        val ids = snapshot.entries.mapTo(HashSet()) { it.id }
        states.values.count { it.deck == deck && it.entryId in ids }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** Guards against double taps while an answer is being recorded. */
    private var answering = false

    /** Words the four choices are drawn from: this deck's core words and the words you're learning. */
    private var choicePool: List<Entry> = emptyList()

    init {
        refreshPlan()
    }

    fun refreshPlan() {
        viewModelScope.launch {
            val plan = buildPlan(study.settings(deck).first())
            val struggling = study.loadedStates().values.count { it.deck == deck && StrugglePolicy.isStruggling(it) }
            _uiState.update {
                it.copy(loading = false, dueCount = plan.due.size, newCount = plan.new.size, strugglingCount = struggling)
            }
        }
    }

    fun start() {
        viewModelScope.launch {
            val settings = study.settings(deck).first()
            val plan = buildPlan(settings)
            val states = study.loadedStates()
            val snapshot = dictionary.snapshot.first { it.isLoaded }
            choicePool = snapshot.entries.filter { e ->
                e.text(settings.direction.answer).isNotBlank() &&
                    (e.coreRankFor(deck.language) != null || ReviewState.keyOf(deck, e.id) in states)
            }
            val sitting = StudySitting.start(plan.due, plan.new, states, deck) { ClozeBuilder.build(it, deck.language) != null }
            game.startRun(deck, practice = false)
            _uiState.update { it.copy(session = prepare(sitting), results = null) }
        }
    }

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
    fun studied() = advance(StepOutcome.SEEN)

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
        updateSession { s ->
            val entry = s.current ?: return@updateSession s
            if (s.revealed) return@updateSession s
            s.copy(revealed = true, check = AnswerChecker.check(s.typed, expectedAnswer(s, entry)))
        }
        val s = _uiState.value.session ?: return
        val entry = s.current ?: return
        if (s.check?.verdict != AnswerVerdict.WRONG) return
        val language = if (s.step == StudyStep.CONTEXT) deck.language else settings.value.direction.answer
        val answered = s.sitting.answered
        viewModelScope.launch {
            val other = confusionTracker.check(deck, entry, s.typed, language) ?: return@launch
            // Only if still on the same exercise.
            updateSession { cur -> if (cur.sitting.answered == answered && cur.current?.id == entry.id) cur.copy(confusedWith = other) else cur }
        }
    }

    /** "I don't know": reveal and count as wrong. */
    fun giveUp() = updateSession { s ->
        if (s.revealed) s else s.copy(revealed = true, check = AnswerCheck(AnswerVerdict.WRONG, s.typed, null))
    }

    /** Grades a recall or sentence step: recorded on the schedule, then up or down the ladder. */
    fun grade(grade: Grade) {
        val session = _uiState.value.session ?: return
        val entry = session.current ?: return
        if (answering || session.step?.isGraded != true) return
        answering = true
        viewModelScope.launch {
            recorder.review(deck, entry.id, grade, session.check?.verdict, session.sitting.isFirstGradeOfNew(entry.id))
            advance(if (grade == Grade.AGAIN) StepOutcome.WRONG else StepOutcome.CORRECT)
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

    private fun advance(outcome: StepOutcome) {
        val session = _uiState.value.session ?: return
        val next = session.sitting.advance(outcome)
        _uiState.update { it.copy(session = prepare(next)) }
        if (next.isFinished) {
            viewModelScope.launch {
                val results = game.finishRun()
                _uiState.update { it.copy(results = results) }
            }
        }
    }

    /** A fresh exercise for the sitting's current card. */
    private fun prepare(sitting: StudySitting): ReviewSession {
        val card = sitting.current ?: return ReviewSession(sitting)
        val direction = settings.value.direction
        return when (card.step) {
            StudyStep.CHOOSE -> ReviewSession(sitting, choice = ChoiceBuilder.build(card.entry, choicePool, direction.answer))
            StudyStep.CONTEXT -> ReviewSession(sitting, cloze = ClozeBuilder.build(card.entry, deck.language))
            else -> ReviewSession(sitting)
        }
    }

    /** The sentence step accepts the word as it appears in the sentence or as the dictionary writes it. */
    private fun expectedAnswer(s: ReviewSession, entry: Entry): String {
        val cloze = s.cloze
        return if (s.step == StudyStep.CONTEXT && cloze != null) "${cloze.answer} / ${entry.text(deck.language)}"
        else entry.text(settings.value.direction.answer)
    }

    private suspend fun buildPlan(settings: StudySettings): ReviewQueue.Plan {
        val snapshot = dictionary.snapshot.first { it.isLoaded }
        val states = study.loadedStates()
        val favorites = dictionary.favoriteIds.first()
        val byId = snapshot.entries.associateBy { it.id }
        val candidates = NewCardPicker.candidates(snapshot.entries, favorites, settings.source, deck) { e ->
            e.text(settings.direction.prompt).isNotBlank() && e.text(settings.direction.answer).isNotBlank()
        }
        return ReviewQueue.plan(deck, byId, states, candidates, today, settings.newPerDay)
    }

    private fun updateSession(transform: (ReviewSession) -> ReviewSession) {
        _uiState.update { s -> s.copy(session = s.session?.let(transform)) }
    }
}
