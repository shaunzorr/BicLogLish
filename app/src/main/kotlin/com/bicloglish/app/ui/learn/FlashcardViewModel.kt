package com.bicloglish.app.ui.learn

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.data.StudyRepository
import com.bicloglish.core.learn.FlashcardDirection
import com.bicloglish.core.learn.FlashcardSession
import com.bicloglish.core.model.Categories
import com.bicloglish.core.model.Category
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Deck choices for flashcards. [category] == null means every topic. */
data class DeckOptions(
    val direction: FlashcardDirection = FlashcardDirection.ENGLISH_TO_BIKOL,
    val category: Category? = null,
    val savedOnly: Boolean = false,
)

data class FlashcardUiState(
    val options: DeckOptions = DeckOptions(),
    val session: FlashcardSession? = null,
)

class FlashcardViewModel(
    private val repository: DictionaryRepository,
    private val study: StudyRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FlashcardUiState())
    val uiState: StateFlow<FlashcardUiState> = _uiState.asStateFlow()

    val availableCategories: StateFlow<List<Category>> = repository.snapshot.map { snapshot ->
        val used = snapshot.entries.map { it.categoryKey }.toSet()
        Categories.all.filter { it.key in used }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun updateOptions(transform: (DeckOptions) -> DeckOptions) {
        _uiState.update { it.copy(options = transform(it.options)) }
    }

    fun start() {
        viewModelScope.launch {
            val options = _uiState.value.options
            val snapshot = repository.snapshot.first { it.isLoaded }
            val favorites = if (options.savedOnly) repository.favoriteIds.first() else emptySet()
            val cards = snapshot.entries
                .filter { options.category == null || it.categoryKey == options.category.key }
                .filter { !options.savedOnly || it.id in favorites }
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
}
