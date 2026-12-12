package com.bicloglish.app.ui.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.core.learn.WordOfTheDay
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.search.SearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class SearchUiState(
    val isLoaded: Boolean = false,
    val hasQuery: Boolean = false,
    val languageFilter: Language? = null,
    val results: List<SearchResult> = emptyList(),
    val wordOfTheDay: Entry? = null,
    val totalEntries: Int = 0,
    val favoriteIds: Set<String> = emptySet(),
)

class SearchViewModel(repository: DictionaryRepository) : ViewModel() {

    /** Held as Compose state (not a Flow) so the text field never lags or jumps its cursor. */
    var query by mutableStateOf("")
        private set

    private val languageFilter = MutableStateFlow<Language?>(null)

    val uiState: StateFlow<SearchUiState> = combine(
        snapshotFlow { query },
        languageFilter,
        repository.snapshot,
        repository.favoriteIds,
    ) { q, filter, snapshot, favorites ->
        val languages = filter?.let { setOf(it) } ?: Language.entries.toSet()
        SearchUiState(
            isLoaded = snapshot.isLoaded,
            hasQuery = q.isNotBlank(),
            languageFilter = filter,
            results = if (q.isBlank()) emptyList() else snapshot.searchEngine.search(q, languages),
            wordOfTheDay = WordOfTheDay.pick(snapshot.entries, LocalDate.now().toEpochDay()),
            totalEntries = snapshot.entries.size,
            favoriteIds = favorites,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun onQueryChange(value: String) {
        query = value
    }

    fun onLanguageFilterChange(language: Language?) {
        languageFilter.value = language
    }
}
