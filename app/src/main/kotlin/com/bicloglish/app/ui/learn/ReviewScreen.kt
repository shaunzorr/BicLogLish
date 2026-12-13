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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.data.NewCardSource
import com.bicloglish.app.data.StudySettings
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.ui.components.ScreenScaffold
import com.bicloglish.app.ui.theme.languageColor
import com.bicloglish.core.learn.FlashcardDirection
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.Grade
import com.bicloglish.core.study.ReviewState
import com.bicloglish.core.study.SrsScheduler
import kotlin.math.roundToInt

@Composable
fun ReviewScreen(
    onBack: () -> Unit,
    viewModel: ReviewViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val states by viewModel.states.collectAsStateWithLifecycle()
    val session = state.session

    ScreenScaffold(
        title = "${viewModel.deck.label} review",
        onBack = { if (session != null) viewModel.endSession() else onBack() },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                session == null -> ReviewStart(
                    deck = viewModel.deck,
                    dueCount = state.dueCount,
                    newCount = state.newCount,
                    settings = settings,
                    onSettingsChange = viewModel::updateSettings,
                    onStart = viewModel::start,
                )
                session.isFinished -> ReviewDone(session.reviewed, onDone = viewModel::endSession)
                else -> ReviewCard(
                    session = session,
                    direction = settings.direction,
                    state = session.current?.let { states?.get(ReviewState.keyOf(viewModel.deck, it.id)) },
                    today = viewModel.today,
                    onReveal = viewModel::reveal,
                    onGrade = viewModel::grade,
                )
            }
        }
    }
}

@Composable
private fun ReviewStart(
    deck: Deck,
    dueCount: Int,
    newCount: Int,
    settings: StudySettings,
    onSettingsChange: ((StudySettings) -> StudySettings) -> Unit,
    onStart: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Today", style = MaterialTheme.typography.labelLarge)
                Text("$dueCount to review · $newCount new", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
        }
        Button(onClick = onStart, enabled = dueCount + newCount > 0, modifier = Modifier.fillMaxWidth()) {
            Text(if (dueCount + newCount > 0) "Start review" else "All done for today")
        }

        Text("New words per day: ${settings.newPerDay}", style = MaterialTheme.typography.titleSmall)
        Slider(
            value = settings.newPerDay.toFloat(),
            onValueChange = { v -> onSettingsChange { it.copy(newPerDay = v.roundToInt()) } },
            valueRange = 0f..30f,
            steps = 5,
        )

        Text("Direction", style = MaterialTheme.typography.titleSmall)
        FlashcardDirection.forDeck(deck).forEach { direction ->
            FilterChip(
                selected = settings.direction == direction,
                onClick = { onSettingsChange { it.copy(direction = direction) } },
                label = { Text(direction.label) },
            )
        }

        Text("New words come from", style = MaterialTheme.typography.titleSmall)
        NewCardSource.entries.forEach { source ->
            FilterChip(
                selected = settings.source == source,
                onClick = { onSettingsChange { it.copy(source = source) } },
                label = { Text(source.label) },
            )
        }
        Text(settings.source.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "Rate honestly: \"Again\" if you didn't know it, \"Hard\" if it took effort, \"Good\" if you knew it, " +
                "\"Easy\" if it was instant. The app schedules each word just before you'd forget it.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ReviewCard(
    session: ReviewSession,
    direction: FlashcardDirection,
    state: ReviewState?,
    today: Long,
    onReveal: () -> Unit,
    onGrade: (Grade) -> Unit,
) {
    val entry = session.current ?: return
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LinearProgressIndicator(
            progress = { if (session.total == 0) 1f else (session.total - session.queue.size).coerceAtLeast(0).toFloat() / session.total },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "${session.queue.size} left" + if (entry.id in session.newIds && state == null) " · new word" else "",
            style = MaterialTheme.typography.bodySmall,
        )
        Card(
            onClick = onReveal,
            modifier = Modifier.fillMaxWidth().weight(1f),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(direction.prompt.displayName, style = MaterialTheme.typography.labelLarge, color = languageColor(direction.prompt))
                Text(entry.text(direction.prompt), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(28.dp))
                if (session.revealed) {
                    Text(direction.answer.displayName, style = MaterialTheme.typography.labelLarge, color = languageColor(direction.answer))
                    Text(
                        entry.text(direction.answer),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = languageColor(direction.answer),
                        textAlign = TextAlign.Center,
                    )
                    val third = com.bicloglish.core.model.Language.entries.firstOrNull { it != direction.prompt && it != direction.answer }
                    if (third != null && entry.text(third).isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text("${third.displayName}: ${entry.text(third)}", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                    }
                    if (entry.exampleBikol.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(entry.exampleBikol, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                        Text(entry.exampleEnglish, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                    }
                } else {
                    Text("Tap to reveal", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (session.revealed) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Grade.entries.forEach { grade ->
                    val colors = when (grade) {
                        Grade.AGAIN -> ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        Grade.HARD -> ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                        Grade.GOOD -> ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        Grade.EASY -> ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
                    }
                    Button(onClick = { onGrade(grade) }, colors = colors, modifier = Modifier.weight(1f)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(grade.label, maxLines = 1)
                            Text(SrsScheduler.previewLabel(state, grade, today), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        } else {
            Button(onClick = onReveal, modifier = Modifier.fillMaxWidth()) { Text("Show answer") }
        }
    }
}

@Composable
private fun ReviewDone(reviewed: Int, onDone: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Done for now", style = MaterialTheme.typography.headlineMedium)
        Text("$reviewed reviews. Come back tomorrow: the words you found hard will be waiting.", textAlign = TextAlign.Center)
        TextButton(onClick = onDone) { Text("Back") }
    }
}
