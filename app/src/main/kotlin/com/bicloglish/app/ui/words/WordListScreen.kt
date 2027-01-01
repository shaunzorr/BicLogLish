package com.bicloglish.app.ui.words

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.ui.components.AppCards
import com.bicloglish.app.ui.components.EmptyState
import com.bicloglish.app.ui.components.ScreenScaffold
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.theme.languageColor
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.study.Deck

@Composable
fun WordListScreen(
    onBack: () -> Unit,
    onEntryClick: (String) -> Unit,
    viewModel: WordListViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(WordTab.COMING) }
    val words = state.lists[tab].orEmpty()
    ScreenScaffold(title = "My words", onBack = onBack) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Deck.entries.forEach { deck ->
                    FilterChip(selected = state.deck == deck, onClick = { viewModel.selectDeck(deck) }, label = { Text(deck.label) })
                }
            }
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WordTab.entries.forEach { t ->
                    FilterChip(selected = tab == t, onClick = { tab = t }, label = { Text(state.lists[t]?.let { "${t.label} ${it.size}" } ?: t.label) })
                }
            }
            Text(
                when (tab) {
                    WordTab.COMING -> "New words, in the order you'll meet them. Skip any you don't need."
                    WordTab.LEARNING -> "Words in your reviews, newest first."
                    WordTab.DROPPED -> "Out of your reviews. Your progress is kept, so bringing one back picks up where you left off."
                },
                style = MaterialTheme.typography.bodySmall,
                color = Arcade.TextDim,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            if (state.loading) {
                CircularProgressIndicator(Modifier.padding(32.dp).align(Alignment.CenterHorizontally))
            } else if (words.isEmpty()) {
                EmptyState("Nothing here", "No ${state.deck.label} words in this list.")
            } else {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(words, key = { it.id }) { entry ->
                        WordRow(
                            entry = entry,
                            language = state.deck.language,
                            action = if (tab == WordTab.DROPPED) "Bring back" else "Skip",
                            onAction = { viewModel.setStudied(entry, study = tab == WordTab.DROPPED) },
                            onClick = { onEntryClick(entry.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WordRow(entry: Entry, language: Language, action: String, onAction: () -> Unit, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick), colors = AppCards.colors(), border = AppCards.border) {
        Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    entry.card(language),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = languageColor(language),
                )
                Text(entry.card(Language.ENGLISH), style = MaterialTheme.typography.bodyMedium, color = Arcade.TextDim)
            }
            TextButton(onClick = onAction) { Text(action) }
        }
    }
}
