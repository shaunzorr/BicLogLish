package com.bicloglish.app.ui.saved

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.core.model.Entry
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class SavedUiState(
    val favorites: List<Entry> = emptyList(),
    val myWords: List<Entry> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
)

class SavedViewModel(repository: DictionaryRepository) : ViewModel() {
    val uiState: StateFlow<SavedUiState> =
        combine(repository.snapshot, repository.favoriteIds) { snapshot, favoriteIds ->
            SavedUiState(
                favorites = snapshot.entries.filter { it.id in favoriteIds }.sortedBy { it.headword.lowercase() },
                myWords = snapshot.entries.filter { it.isUserEntry }.sortedBy { it.headword.lowercase() },
                favoriteIds = favoriteIds,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SavedUiState())
}
