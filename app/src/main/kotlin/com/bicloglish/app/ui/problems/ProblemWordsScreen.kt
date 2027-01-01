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
import com.bicloglish.core.model.Language
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.TroublePolicy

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
                "A word lands here after ${TroublePolicy.MIN_MISSES} misses. Each time you recall it in a review on a later day it gets one " +
                    "step closer to leaving (two after a week's gap); another miss sets it back. " +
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
                    "Words you keep missing in your ${state.deck.label} reviews show up here, and leave once they've stuck.",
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
                    word.entry.card(deck.language),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = languageColor(deck.language),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${word.state.trouble} TO GO",
                    style = labelCaps(12),
                    color = if (word.struggling) Arcade.Danger else Arcade.TextDim,
                )
            }
            Text("Missed ${word.state.misses}× so far", style = MaterialTheme.typography.labelMedium, color = Arcade.TextDim)
            Text(word.entry.card(Language.ENGLISH), style = MaterialTheme.typography.bodyMedium, color = Arcade.TextDim, maxLines = 2, overflow = TextOverflow.Ellipsis)
            word.hook?.let { Text(it, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = Arcade.Text) }
                ?: Text("No memory hook yet: tap to add one", style = MaterialTheme.typography.bodySmall, color = Arcade.Primary)
        }
    }
}
