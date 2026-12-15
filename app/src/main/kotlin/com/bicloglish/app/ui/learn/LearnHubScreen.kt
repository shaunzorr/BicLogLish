package com.bicloglish.app.ui.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.data.ProgressRepository
import com.bicloglish.app.data.StudyRepository
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.ui.components.ScreenScaffold
import com.bicloglish.app.ui.theme.languageColor
import com.bicloglish.core.progress.StreakStats
import com.bicloglish.core.study.Deck
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class DeckSummary(val deck: Deck, val dueCount: Int, val learnedCount: Int, val stats: StreakStats?)

data class LearnHubUiState(val decks: List<DeckSummary> = emptyList())

class LearnHubViewModel(
    dictionary: DictionaryRepository,
    study: StudyRepository,
    progress: ProgressRepository,
) : ViewModel() {
    val uiState: StateFlow<LearnHubUiState> = combine(
        dictionary.snapshot,
        study.states,
        progress.stats(Deck.BIKOL),
        progress.stats(Deck.TAGALOG),
    ) { snapshot, states, bikolStats, tagalogStats ->
        val today = LocalDate.now().toEpochDay()
        val known = states.orEmpty().values.filter { snapshot.entry(it.entryId) != null }
        LearnHubUiState(
            Deck.entries.map { deck ->
                val deckStates = known.filter { it.deck == deck }
                DeckSummary(
                    deck = deck,
                    dueCount = deckStates.count { it.isDue(today) },
                    learnedCount = deckStates.size,
                    stats = if (deck == Deck.BIKOL) bikolStats else tagalogStats,
                )
            }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LearnHubUiState())
}

@Composable
fun LearnHubScreen(
    onReview: (Deck) -> Unit,
    onPractice: () -> Unit,
    onGrammar: () -> Unit,
    onGoals: () -> Unit,
    viewModel: LearnHubViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    ScreenScaffold(title = "Learn") { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                state.decks.forEach { summary ->
                    StreakCard(summary, onClick = onGoals, modifier = Modifier.weight(1f))
                }
            }
            state.decks.forEach { summary ->
                HubCard(
                    title = "${summary.deck.label} review",
                    subtitle = when {
                        summary.learnedCount == 0 -> "Start learning ${summary.deck.label} with spaced repetition"
                        summary.dueCount == 0 -> "Nothing due · ${summary.learnedCount} words in your deck"
                        else -> "${summary.dueCount} due now · ${summary.learnedCount} words in your deck"
                    },
                    color = languageColor(summary.deck.language).copy(alpha = 0.18f),
                    onClick = { onReview(summary.deck) },
                )
            }
            HubCard(
                title = "Free practice",
                subtitle = "Practise all the words you're learning (hardest first), your saved words or any topic. Counts toward your streak.",
                color = MaterialTheme.colorScheme.surfaceVariant,
                onClick = onPractice,
            )
            HubCard(
                title = "Grammar guide",
                subtitle = "Markers, pronouns, verbs and how Bikol differs from Tagalog",
                color = MaterialTheme.colorScheme.surfaceVariant,
                onClick = onGrammar,
            )
            HubCard(
                title = "Goals & reminders",
                subtitle = "Daily goals, rest days, streak calendar and reminder times",
                color = MaterialTheme.colorScheme.surfaceVariant,
                onClick = onGoals,
            )
        }
    }
}

@Composable
private fun StreakCard(summary: DeckSummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val stats = summary.stats
    Card(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = languageColor(summary.deck.language).copy(alpha = 0.12f)),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(summary.deck.label, style = MaterialTheme.typography.labelLarge, color = languageColor(summary.deck.language))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if ((stats?.current ?: 0) > 0) "🔥" else "○", style = MaterialTheme.typography.headlineSmall)
                Text(
                    " ${stats?.current ?: 0} day${if (stats?.current == 1) "" else "s"}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (stats != null) {
                LinearProgressIndicator(
                    progress = { (stats.todayCount.toFloat() / stats.target).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    if (stats.todayMet) "Today's goal done ✓" else "${stats.todayCount}/${stats.target} today",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text("Best: ${stats.best}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HubCard(title: String, subtitle: String, color: Color, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = color),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
