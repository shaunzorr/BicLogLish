package com.bicloglish.app.ui.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.ui.components.ScreenScaffold
import com.bicloglish.app.ui.components.SpeakButton
import com.bicloglish.app.ui.components.SimpleDropdown
import com.bicloglish.app.ui.theme.languageColor
import com.bicloglish.core.learn.FlashcardDirection
import com.bicloglish.core.learn.FlashcardSession
import com.bicloglish.core.model.Category
import com.bicloglish.core.learn.PracticeOrder
import com.bicloglish.core.study.Deck

@Composable
fun FlashcardScreen(
    onBack: () -> Unit,
    viewModel: FlashcardViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val categories by viewModel.availableCategories.collectAsStateWithLifecycle()
    val learningCounts by viewModel.learningCounts.collectAsStateWithLifecycle()
    val session = state.session

    ScreenScaffold(
        title = "Free practice",
        onBack = onBack,
        actions = {
            if (session != null) {
                IconButton(onClick = viewModel::endSession) { Icon(Icons.Filled.Close, contentDescription = "End session") }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                session == null -> DeckSetup(
                    options = state.options,
                    categories = categories,
                    learningCounts = learningCounts,
                    onOptionsChange = viewModel::updateOptions,
                    onStart = viewModel::start,
                )
                session.total == 0 -> Finished(
                    title = "No cards",
                    message = if (state.options.pool == PracticePool.LEARNING) {
                        "No ${state.options.direction.deck.label} words in your review deck yet. Do a review first to start learning some."
                    } else {
                        "This deck is empty. Pick another topic, or save some words first."
                    },
                    onDone = viewModel::endSession,
                )
                session.isFinished -> Finished(
                    title = "Done!",
                    message = "You learned ${session.total} cards in ${session.attempts} attempts.",
                    onDone = viewModel::endSession,
                )
                else -> CardRound(
                    session = session,
                    direction = state.options.direction,
                    onReveal = viewModel::reveal,
                    onKnown = viewModel::markKnown,
                    onAgain = viewModel::markAgain,
                )
            }
        }
    }
}

@Composable
private fun DeckSetup(
    options: DeckOptions,
    categories: List<Category>,
    learningCounts: Map<Deck, Int>,
    onOptionsChange: ((DeckOptions) -> DeckOptions) -> Unit,
    onStart: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Direction", style = MaterialTheme.typography.titleSmall)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FlashcardDirection.entries.forEach { direction ->
                FilterChip(
                    selected = options.direction == direction,
                    onClick = { onOptionsChange { it.copy(direction = direction) } },
                    label = { Text(direction.label) },
                )
            }
        }

        Text("Practise", style = MaterialTheme.typography.titleSmall)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PracticePool.entries.forEach { pool ->
                val label = if (pool == PracticePool.LEARNING) {
                    val deck = options.direction.deck
                    "${pool.label}: ${learningCounts[deck] ?: 0} ${deck.label}"
                } else pool.label
                FilterChip(
                    selected = options.pool == pool,
                    onClick = { onOptionsChange { it.copy(pool = pool) } },
                    label = { Text(label) },
                )
            }
        }

        when (options.pool) {
            PracticePool.LEARNING -> {
                Text("Order", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PracticeOrder.entries.forEach { order ->
                        FilterChip(
                            selected = options.order == order,
                            onClick = { onOptionsChange { it.copy(order = order) } },
                            label = { Text(order.label) },
                        )
                    }
                }
                Text(
                    "Hardest first picks the words you've forgotten most often.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            PracticePool.TOPIC -> SimpleDropdown(
                label = "Topic",
                options = listOf<Category?>(null) + categories,
                selected = options.category,
                optionLabel = { it?.label ?: "All topics" },
                onSelect = { category -> onOptionsChange { it.copy(category = category) } },
                modifier = Modifier.fillMaxWidth(),
            )
            PracticePool.SAVED -> Unit
        }

        Text("Cards per round", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(10, 20, 50, null).forEach { size ->
                FilterChip(
                    selected = options.limit == size,
                    onClick = { onOptionsChange { it.copy(limit = size) } },
                    label = { Text(size?.toString() ?: "All") },
                )
            }
        }

        Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) { Text("Start") }

        Text(
            "Cards you miss come back at the end until you get every one right. Every answer counts toward " +
                "that language's daily goal and streak, but doesn't change your review schedule.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CardRound(
    session: FlashcardSession,
    direction: FlashcardDirection,
    onReveal: () -> Unit,
    onKnown: () -> Unit,
    onAgain: () -> Unit,
) {
    val entry = session.current ?: return
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        LinearProgressIndicator(
            progress = { session.known.toFloat() / session.total },
            modifier = Modifier.fillMaxWidth(),
        )
        Text("${session.known} of ${session.total} learned · ${session.remaining} left", style = MaterialTheme.typography.bodySmall)

        Card(
            onClick = onReveal,
            modifier = Modifier.fillMaxWidth().weight(1f),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(direction.prompt.displayName, style = MaterialTheme.typography.labelLarge, color = languageColor(direction.prompt))
                Text(
                    entry.text(direction.prompt),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                SpeakButton(entry.text(direction.prompt), direction.prompt)
                Spacer(Modifier.height(32.dp))
                if (session.revealed) {
                    Text(direction.answer.displayName, style = MaterialTheme.typography.labelLarge, color = languageColor(direction.answer))
                    Text(
                        entry.text(direction.answer),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = languageColor(direction.answer),
                        textAlign = TextAlign.Center,
                    )
                    SpeakButton(entry.text(direction.answer), direction.answer)
                    if (entry.note.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(entry.note, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    }
                } else {
                    Text("Tap to reveal", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onAgain, enabled = session.revealed, modifier = Modifier.weight(1f)) { Text("Again") }
            Button(onClick = onKnown, enabled = session.revealed, modifier = Modifier.weight(1f)) { Text("Got it") }
        }
    }
}

@Composable
private fun Finished(title: String, message: String, onDone: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(message, textAlign = TextAlign.Center)
        Button(onClick = onDone) { Text("New deck") }
    }
}
