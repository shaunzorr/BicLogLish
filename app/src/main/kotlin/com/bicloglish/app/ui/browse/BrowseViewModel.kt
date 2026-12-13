package com.bicloglish.app.ui.browse

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.ui.navigation.Routes
import com.bicloglish.core.model.Categories
import com.bicloglish.core.model.Category
import com.bicloglish.core.model.Entry
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class CategorySummary(val category: Category, val count: Int)

class BrowseViewModel(repository: DictionaryRepository) : ViewModel() {
    val categories: StateFlow<List<CategorySummary>> = repository.snapshot.map { snapshot ->
        val counts = snapshot.entries
            .filterNot { snapshot.families.isRedundantDerived(it) }
            .groupingBy { it.categoryKey }.eachCount()
        val known = Categories.all.map { it.key }.toSet()
        val ordered = Categories.all.map { it.key } + counts.keys.filter { it !in known && it.isNotBlank() }.sorted()
        ordered.mapNotNull { key -> counts[key]?.let { CategorySummary(Categories.forKey(key), it) } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

data class CategoryEntriesUiState(
    val category: Category,
    val entries: List<Entry> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
)

class CategoryEntriesViewModel(
    savedStateHandle: SavedStateHandle,
    repository: DictionaryRepository,
) : ViewModel() {
    private val category = Categories.forKey(checkNotNull(savedStateHandle.get<String>(Routes.ARG_CATEGORY)))

    val uiState: StateFlow<CategoryEntriesUiState> =
        combine(repository.snapshot, repository.favoriteIds) { snapshot, favorites ->
            CategoryEntriesUiState(
                category = category,
                entries = snapshot.entries.filter {
                    it.categoryKey == category.key && !snapshot.families.isRedundantDerived(it)
                },
                favoriteIds = favorites,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoryEntriesUiState(category))
}
