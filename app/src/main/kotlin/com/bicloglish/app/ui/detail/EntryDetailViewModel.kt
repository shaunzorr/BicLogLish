package com.bicloglish.app.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bicloglish.app.data.DictionaryRepository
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
)

class EntryDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: DictionaryRepository,
) : ViewModel() {
    private val entryId: String = checkNotNull(savedStateHandle.get<String>(Routes.ARG_ID))

    val uiState: StateFlow<EntryDetailUiState> =
        combine(repository.snapshot, repository.favoriteIds) { snapshot, favorites ->
            EntryDetailUiState(
                isLoaded = snapshot.isLoaded,
                entry = snapshot.entry(entryId),
                isFavorite = entryId in favorites,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EntryDetailUiState())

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
