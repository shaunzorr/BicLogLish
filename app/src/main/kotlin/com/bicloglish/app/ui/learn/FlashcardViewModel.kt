package com.bicloglish.app.ui.learn

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.data.StudyRepository
import com.bicloglish.app.ui.navigation.Routes
import com.bicloglish.core.learn.FlashcardDirection
import com.bicloglish.core.learn.FlashcardSession
import com.bicloglish.core.learn.PracticeDeck
import com.bicloglish.core.learn.PracticeOrder
import com.bicloglish.core.model.Categories
import com.bicloglish.core.model.Category
import com.bicloglish.core.model.Entry
import com.bicloglish.core.study.Deck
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

/** Which words a practice round draws from. */
enum class PracticePool(val label: String) {
    LEARNING("Words I'm learning"),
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
)

data class FlashcardUiState(
    val options: DeckOptions = DeckOptions(),
    val session: FlashcardSession? = null,
)

class FlashcardViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: DictionaryRepository,
    private val study: StudyRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FlashcardUiState())
    val uiState: StateFlow<FlashcardUiState> = _uiState.asStateFlow()

    val availableCategories: StateFlow<List<Category>> = repository.snapshot.map { snapshot ->
        val used = snapshot.entries.map { it.categoryKey }.toSet()
        Categories.all.filter { it.key in used }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** How many words each language's review deck holds. */
    val learningCounts: StateFlow<Map<Deck, Int>> = combine(repository.snapshot, study.states.filterNotNull()) { snapshot, states ->
        val byId = snapshot.entries.associateBy { it.id }
        Deck.entries.associateWith { PracticeDeck.learning(byId, states, it).size }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    init {
        // Opened from a review screen: practise that language's whole deck straight away.
        savedStateHandle.get<String>(Routes.ARG_DECK)?.let(Deck::fromCode)?.let { deck ->
            viewModelScope.launch {
                val direction = study.settings(deck).first().direction
                updateOptions { DeckOptions(direction = direction, pool = PracticePool.LEARNING) }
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
            val snapshot = repository.snapshot.first { it.isLoaded }
            val usable = { e: Entry -> e.text(options.direction.prompt).isNotBlank() && e.text(options.direction.answer).isNotBlank() }
            val cards = when (options.pool) {
                PracticePool.LEARNING -> {
                    val learning = PracticeDeck.learning(snapshot.entries.associateBy { it.id }, study.loadedStates(), options.direction.deck)
                        .filter { usable(it.first) }
                    PracticeDeck.select(learning, options.order, options.limit)
                }
                PracticePool.SAVED -> {
                    val favorites = repository.favoriteIds.first()
                    snapshot.entries.filter { it.id in favorites && usable(it) }.limited(options.limit)
                }
                PracticePool.TOPIC -> snapshot.entries
                    .filter { (options.category == null || it.categoryKey == options.category.key) && usable(it) }
                    .limited(options.limit)
            }
            _uiState.update { it.copy(session = FlashcardSession.start(cards, options.direction)) }
        }
    }

    fun reveal() = updateSession { it.reveal() }

    fun markKnown() {
        countPractice()
        updateSession { it.markKnown() }
    }

    fun markAgain() {
        countPractice()
        updateSession { it.markAgain() }
    }

    /** Every practice answer counts toward the language's daily goal and streak. */
    private fun countPractice() {
        val deck = _uiState.value.options.direction.deck
        viewModelScope.launch { study.recordPractice(deck, LocalDate.now().toEpochDay()) }
    }

    fun endSession() {
        _uiState.update { it.copy(session = null) }
    }

    private fun updateSession(transform: (FlashcardSession) -> FlashcardSession) {
        _uiState.update { state -> state.copy(session = state.session?.let(transform)) }
    }

    private fun List<Entry>.limited(limit: Int?): List<Entry> =
        if (limit == null || limit <= 0) this else shuffled().take(limit)
}
