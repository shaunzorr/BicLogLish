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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.bicloglish.app.game.Cue
import com.bicloglish.app.ui.fx.BurstPreset
import com.bicloglish.app.ui.fx.FlipCard
import com.bicloglish.app.ui.fx.GameButton
import com.bicloglish.app.ui.fx.LocalFx
import com.bicloglish.app.ui.game.GlowProgress
import com.bicloglish.app.ui.game.SessionHud
import com.bicloglish.app.ui.game.SessionResults
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.theme.displayStyle
import com.bicloglish.app.ui.theme.labelCaps
import com.bicloglish.app.ui.theme.WordStyle
import com.bicloglish.core.game.LevelProgress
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
    val run by viewModel.run.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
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
                session.isFinished -> {
                    val results = state.results
                    if (results == null) {
                        Finished(
                            title = "Done!",
                            message = "You learned ${session.total} cards in ${session.attempts} attempts.",
                            onDone = viewModel::endSession,
                        )
                    } else {
                        SessionResults(run = results, progress = profile?.level, onContinue = viewModel::endSession)
                    }
                }
                else -> CardRound(
                    session = session,
                    combo = run?.combo ?: 0,
                    level = profile?.level,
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

        GameButton(onClick = onStart, color = languageColor(options.direction.deck.language), height = 60.dp, modifier = Modifier.fillMaxWidth()) {
            Text("Start practice", style = displayStyle(20))
        }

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
    combo: Int,
    level: LevelProgress?,
    direction: FlashcardDirection,
    onReveal: () -> Unit,
    onKnown: () -> Unit,
    onAgain: () -> Unit,
) {
    val entry = session.current ?: return
    val fx = LocalFx.current
    var misses by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SessionHud(combo, level)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlowProgress(session.known.toFloat() / session.total.coerceAtLeast(1), languageColor(direction.answer), Modifier.weight(1f))
            Text("${session.known}/${session.total}", style = MaterialTheme.typography.labelLarge, color = Arcade.TextDim)
        }
        key(entry.id, session.attempts) {
            FlipCard(
                revealed = session.revealed,
                accent = languageColor(direction.prompt),
                shakeKey = misses.takeIf { it > 0 },
                onClick = if (!session.revealed) onReveal else null,
                modifier = Modifier.fillMaxWidth().weight(1f),
                front = {
                    Text(direction.prompt.displayName.uppercase(), style = labelCaps(13), color = languageColor(direction.prompt))
                    Text(entry.text(direction.prompt), style = WordStyle, color = Arcade.Text, textAlign = TextAlign.Center)
                    SpeakButton(entry.text(direction.prompt), direction.prompt)
                    Spacer(Modifier.height(24.dp))
                    Text("Tap to flip", style = MaterialTheme.typography.labelMedium, color = Arcade.TextDim)
                },
                back = {
                    Text(entry.text(direction.prompt), style = MaterialTheme.typography.titleMedium, color = Arcade.TextDim, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Text(direction.answer.displayName.uppercase(), style = labelCaps(13), color = languageColor(direction.answer))
                    Text(entry.text(direction.answer), style = WordStyle, color = Arcade.Text, textAlign = TextAlign.Center)
                    SpeakButton(entry.text(direction.answer), direction.answer)
                    if (entry.note.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(entry.note, style = MaterialTheme.typography.bodyMedium, color = Arcade.TextDim, textAlign = TextAlign.Center)
                    }
                },
            )
        }
        if (session.revealed) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GameButton(
                    onClick = {
                        fx.feedback?.play(Cue.WRONG)
                        fx.burst(BurstPreset.MISS, palette = Arcade.missPalette)
                        misses++
                        onAgain()
                    },
                    color = Arcade.Danger,
                    cue = null,
                    modifier = Modifier.weight(1f),
                ) { Text("Again") }
                GameButton(onClick = onKnown, color = Arcade.Success, cue = null, modifier = Modifier.weight(1f)) {
                    Text("Got it")
                }
            }
        } else {
            GameButton(onClick = onReveal, color = Arcade.Primary, cue = null, modifier = Modifier.fillMaxWidth()) {
                Text("Show answer")
            }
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
        GameButton(onClick = onDone, color = Arcade.Primary) { Text("New deck") }
    }
}
