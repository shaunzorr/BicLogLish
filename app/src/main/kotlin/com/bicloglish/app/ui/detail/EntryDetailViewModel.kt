package com.bicloglish.app.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.data.MemoryHookRepository
import com.bicloglish.core.model.Language
import com.bicloglish.core.morphology.WordBreakdown
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.ReviewState
import com.bicloglish.app.ui.navigation.Routes
import com.bicloglish.core.model.Entry
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class EntryDetailUiState(
    val isLoaded: Boolean = false,
    val entry: Entry? = null,
    val isFavorite: Boolean = false,
    val family: List<Entry> = emptyList(),
    /** How the Tagalog and Bikol words are built, where that can be worked out. */
    val breakdowns: List<WordBreakdown> = emptyList(),
    /** Your memory hooks for this word, per language. */
    val hooks: Map<Deck, String> = emptyMap(),
)

class EntryDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: DictionaryRepository,
    private val hookRepository: MemoryHookRepository,
) : ViewModel() {
    private val entryId: String = checkNotNull(savedStateHandle.get<String>(Routes.ARG_ID))

    val uiState: StateFlow<EntryDetailUiState> =
        combine(repository.snapshot, repository.favoriteIds, hookRepository.hooks) { snapshot, favorites, hooks ->
            val entry = snapshot.entry(entryId)
            EntryDetailUiState(
                isLoaded = snapshot.isLoaded,
                entry = entry,
                isFavorite = entryId in favorites,
                family = entry?.let { snapshot.families.familyOf(it) }.orEmpty().take(MAX_FAMILY),
                breakdowns = entry?.let { e ->
                    listOf(Language.TAGALOG, Language.BIKOL).flatMap { snapshot.breakdowns.of(e, it) }
                }.orEmpty(),
                hooks = Deck.entries.mapNotNull { deck ->
                    hooks?.get(ReviewState.keyOf(deck, entryId))?.let { deck to it }
                }.toMap(),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EntryDetailUiState())

    private companion object {
        const val MAX_FAMILY = 40
    }

    fun saveHook(deck: Deck, hook: String) {
        viewModelScope.launch { hookRepository.set(deck, entryId, hook) }
    }

    fun toggleFavorite() {
        viewModelScope.launch { repository.toggleFavorite(entryId) }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteUserEntry(entryId)
            onDeleted()
        }
    }
}
