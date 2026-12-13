package com.bicloglish.app.ui.learn

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.data.NewCardSource
import com.bicloglish.app.data.StudyRepository
import com.bicloglish.app.data.StudySettings
import com.bicloglish.app.ui.navigation.Routes
import com.bicloglish.core.family.WordFamilies
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.EntrySource
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.Grade
import com.bicloglish.core.study.ReviewQueue
import com.bicloglish.core.study.ReviewState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    val reviewed: Int = 0,
    val total: Int = queue.size,
) {
    val current: Entry? get() = queue.firstOrNull()
    val isFinished: Boolean get() = queue.isEmpty()
}

data class ReviewUiState(
    val loading: Boolean = true,
    val session: ReviewSession? = null,
    val dueCount: Int = 0,
    val newCount: Int = 0,
)

class ReviewViewModel(
    savedStateHandle: SavedStateHandle,
    private val dictionary: DictionaryRepository,
    private val study: StudyRepository,
) : ViewModel() {

    val deck: Deck = savedStateHandle.get<String>(Routes.ARG_DECK)?.let(Deck::fromCode) ?: Deck.BIKOL

    private val _uiState = MutableStateFlow(ReviewUiState())
    val uiState: StateFlow<ReviewUiState> = _uiState.asStateFlow()

    val settings: StateFlow<StudySettings> =
        study.settings(deck).stateIn(viewModelScope, SharingStarted.Eagerly, StudySettings.defaultFor(deck))

    /** Review states, for showing the interval each grade would give. */
    val states: StateFlow<Map<String, ReviewState>?> = study.states

    val today: Long get() = LocalDate.now().toEpochDay()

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
            _uiState.update {
                it.copy(session = ReviewSession(queue = plan.all, newIds = plan.new.map { e -> e.id }.toSet()))
            }
        }
    }

    fun reveal() = updateSession { it.copy(revealed = true) }

    fun grade(grade: Grade) {
        val session = _uiState.value.session ?: return
        val entry = session.current ?: return
        viewModelScope.launch {
            study.record(deck, entry.id, grade, today)
            updateSession { s ->
                val rest = s.queue.drop(1)
                s.copy(
                    queue = if (grade == Grade.AGAIN) rest + entry else rest,
                    revealed = false,
                    reviewed = s.reviewed + 1,
                )
            }
        }
    }

    fun endSession() {
        _uiState.update { it.copy(session = null) }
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
        val usable = { e: Entry -> e.text(settings.direction.prompt).isNotBlank() && e.text(settings.direction.answer).isNotBlank() }

        val mine = snapshot.entries.filter { it.id in favorites || it.source == EntrySource.USER }
        val starter = snapshot.entries.filter { it.source == EntrySource.BUILT_IN && it.origin.isBlank() }
        val rest = snapshot.entries.filter {
            it.isFromWiktionary && !it.isRare && !WordFamilies.isDerived(it)
        }
        val candidates = when (settings.source) {
            NewCardSource.SAVED_AND_STARTER -> mine + starter
            NewCardSource.SAVED_ONLY -> mine
            NewCardSource.ALL -> mine + starter + rest
        }.filter(usable)

        return ReviewQueue.plan(deck, byId, states, candidates, today, settings.newPerDay)
    }

    private fun updateSession(transform: (ReviewSession) -> ReviewSession) {
        _uiState.update { s -> s.copy(session = s.session?.let(transform)) }
    }
}
