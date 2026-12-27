package com.bicloglish.app.ui.problems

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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.ui.components.AppCards
import com.bicloglish.app.ui.components.EmptyState
import com.bicloglish.app.ui.components.ScreenScaffold
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.theme.labelCaps
import com.bicloglish.app.ui.theme.languageColor
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.StrugglePolicy

@Composable
fun ProblemWordsScreen(
    onBack: () -> Unit,
    onEntryClick: (String) -> Unit,
    onConfusedPairs: (Deck) -> Unit,
    viewModel: ProblemWordsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ScreenScaffold(title = "Problem words", onBack = onBack) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Deck.entries.forEach { deck ->
                    FilterChip(selected = state.deck == deck, onClick = { viewModel.selectDeck(deck) }, label = { Text(deck.label) })
                }
            }
            Text(
                "Words you've missed more than once. Missed ${StrugglePolicy.MISSES}+ times and they get a rescue round in " +
                    "your review: study first, pick from four, then type. ${StrugglePolicy.RECOVERED_STREAK} right in a row and they're off this list's red zone. " +
                    "Open one to write a memory hook: it shows on the card every time.",
                style = MaterialTheme.typography.bodySmall,
                color = Arcade.TextDim,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            TextButton(onClick = { onConfusedPairs(state.deck) }, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text("Mixing two words up? Drill them in Confused pairs ›")
            }
            when {
                state.loading -> Unit
                state.words.isEmpty() -> EmptyState(
                    "Nothing here yet",
                    "Words you miss more than once in your ${state.deck.label} reviews will show up here.",
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.words, key = { it.entry.id }) { word ->
                        ProblemWordRow(word, state.deck, onClick = { onEntryClick(word.entry.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ProblemWordRow(word: ProblemWord, deck: Deck, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = AppCards.colors(),
        border = AppCards.border,
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    word.entry.text(deck.language),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = languageColor(deck.language),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (word.struggling) "MISSED ${word.state.misses}×" else "missed ${word.state.misses}×",
                    style = labelCaps(12),
                    color = if (word.struggling) Arcade.Danger else Arcade.TextDim,
                )
            }
            Text(word.entry.english, style = MaterialTheme.typography.bodyMedium, color = Arcade.TextDim, maxLines = 2, overflow = TextOverflow.Ellipsis)
            word.hook?.let { Text(it, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = Arcade.Text) }
                ?: Text("No memory hook yet: tap to add one", style = MaterialTheme.typography.bodySmall, color = Arcade.Primary)
        }
    }
}
