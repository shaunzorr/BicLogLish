package com.bicloglish.app.ui.learn

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.data.StudyRepository
import com.bicloglish.app.data.StudySettings
import com.bicloglish.app.game.AnswerRecorder
import com.bicloglish.app.game.GameRepository
import com.bicloglish.core.game.PlayerProfile
import com.bicloglish.core.game.SessionRun
import com.bicloglish.app.ui.navigation.Routes
import com.bicloglish.core.learn.AnswerCheck
import com.bicloglish.core.learn.AnswerChecker
import com.bicloglish.core.learn.AnswerVerdict
import com.bicloglish.core.model.Entry
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.Grade
import com.bicloglish.core.study.NewCardPicker
import com.bicloglish.core.study.ReviewQueue
import com.bicloglish.core.study.ReviewState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/** One review sitting. Cards graded "Again" go to the back of the queue and come round again. */
data class ReviewSession(
    val queue: List<Entry>,
    val newIds: Set<String>,
    val revealed: Boolean = false,
    /** Typing mode: what's in the answer box, and the mark once checked. */
    val typed: String = "",
    val check: AnswerCheck? = null,
    val reviewed: Int = 0,
    val total: Int = queue.size,
    /** Cards answered at least once this sitting (a new word only counts as new the first time). */
    val seen: Set<String> = emptySet(),
) {
    val current: Entry? get() = queue.firstOrNull()
    val isFinished: Boolean get() = queue.isEmpty()
}

data class ReviewUiState(
    val loading: Boolean = true,
    val session: ReviewSession? = null,
    val dueCount: Int = 0,
    val newCount: Int = 0,
    /** Final tallies once the queue is empty, for the results screen. */
    val results: SessionRun? = null,
)

class ReviewViewModel(
    savedStateHandle: SavedStateHandle,
    private val dictionary: DictionaryRepository,
    private val study: StudyRepository,
    private val recorder: AnswerRecorder,
    private val game: GameRepository,
) : ViewModel() {

    val deck: Deck = savedStateHandle.get<String>(Routes.ARG_DECK)?.let(Deck::fromCode) ?: Deck.BIKOL

    private val _uiState = MutableStateFlow(ReviewUiState())
    val uiState: StateFlow<ReviewUiState> = _uiState.asStateFlow()

    val settings: StateFlow<StudySettings> =
        study.settings(deck).stateIn(viewModelScope, SharingStarted.Eagerly, StudySettings.defaultFor(deck))

    /** Review states, for showing the interval each grade would give. */
    val states: StateFlow<Map<String, ReviewState>?> = study.states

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

    init {
        refreshPlan()
    }

    fun refreshPlan() {
        viewModelScope.launch {
            val plan = buildPlan(study.settings(deck).first())
            _uiState.update { it.copy(loading = false, dueCount = plan.due.size, newCount = plan.new.size) }
        }
    }

    fun start() {
        viewModelScope.launch {
            val plan = buildPlan(study.settings(deck).first())
            game.startRun(deck, practice = false)
            _uiState.update {
                it.copy(session = ReviewSession(queue = plan.all, newIds = plan.new.map { e -> e.id }.toSet()), results = null)
            }
        }
    }

    fun reveal() = updateSession { it.copy(revealed = true) }

    fun onTypedChange(text: String) = updateSession { if (it.revealed) it else it.copy(typed = text) }

    /** Marks the typed answer and reveals the card. */
    fun checkTyped() = updateSession { s ->
        val entry = s.current ?: return@updateSession s
        if (s.revealed) return@updateSession s
        s.copy(revealed = true, check = AnswerChecker.check(s.typed, entry.text(settings.value.direction.answer)))
    }

    /** "I don't know": reveal and count as wrong. */
    fun giveUp() = updateSession { s ->
        if (s.revealed) s else s.copy(revealed = true, check = AnswerCheck(AnswerVerdict.WRONG, s.typed, null))
    }

    fun grade(grade: Grade) {
        val session = _uiState.value.session ?: return
        val entry = session.current ?: return
        if (answering) return
        answering = true
        viewModelScope.launch {
            val isNew = entry.id in session.newIds && entry.id !in session.seen
            recorder.review(deck, entry.id, grade, session.check?.verdict, isNew)
            updateSession { s ->
                val rest = s.queue.drop(1)
                s.copy(
                    queue = if (grade == Grade.AGAIN) rest + entry else rest,
                    revealed = false,
                    typed = "",
                    check = null,
                    reviewed = s.reviewed + 1,
                    seen = s.seen + entry.id,
                )
            }
            if (_uiState.value.session?.isFinished == true) {
                val results = game.finishRun()
                _uiState.update { it.copy(results = results) }
            }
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
