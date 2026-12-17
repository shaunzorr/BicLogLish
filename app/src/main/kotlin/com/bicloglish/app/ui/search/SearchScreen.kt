package com.bicloglish.app.ui.search

import androidx.compose.foundation.layout.Arrangement
import com.bicloglish.app.ui.theme.labelCaps
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.components.AppCards
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.ui.components.EmptyState
import com.bicloglish.app.ui.components.EntryCard
import com.bicloglish.app.ui.components.ScreenScaffold
import com.bicloglish.app.ui.theme.languageColor
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language

@Composable
fun SearchScreen(
    onEntryClick: (String) -> Unit,
    viewModel: SearchViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current

    ScreenScaffold(title = "BicLogLish") { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = viewModel.query,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                placeholder = { Text("Search English, Bikol or Tagalog") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (viewModel.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onQueryChange("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            )
            LanguageFilterRow(selected = state.languageFilter, onSelect = viewModel::onLanguageFilterChange)

            when {
                !state.isLoaded -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                !state.hasQuery -> HomeContent(state.wordOfTheDay, state.totalEntries, onEntryClick)
                state.results.isEmpty() -> EmptyState(
                    title = "No matches",
                    message = "Try a shorter word, another spelling, or add it yourself from the Saved tab.",
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.results, key = { it.entry.id }) { result ->
                        EntryCard(
                            entry = result.entry,
                            preferred = result.matchedLanguage,
                            isFavorite = result.entry.id in state.favoriteIds,
                            onClick = { onEntryClick(result.entry.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageFilterRow(selected: Language?, onSelect: (Language?) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text("All") })
        Language.entries.forEach { language ->
            FilterChip(
                selected = selected == language,
                onClick = { onSelect(language) },
                label = { Text(language.displayName) },
            )
        }
    }
}

@Composable
private fun HomeContent(wordOfTheDay: Entry?, totalEntries: Int, onEntryClick: (String) -> Unit) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (wordOfTheDay != null) {
            Card(
                onClick = { onEntryClick(wordOfTheDay.id) },
                colors = AppCards.colors(),
                border = AppCards.border,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("WORD OF THE DAY", style = labelCaps(12), color = Arcade.TextDim)
                    Text(
                        wordOfTheDay.bikol,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = languageColor(Language.BIKOL),
                    )
                    Text("English: ${wordOfTheDay.english}", style = MaterialTheme.typography.bodyLarge, color = Arcade.Text)
                    if (wordOfTheDay.tagalog.isNotBlank()) {
                        Text("Tagalog: ${wordOfTheDay.tagalog}", style = MaterialTheme.typography.bodyLarge, color = Arcade.Text)
                    }
                }
            }
        }
        Text(
            "$totalEntries words and phrases. Type in any of the three languages; " +
                "use the chips to search only one.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
