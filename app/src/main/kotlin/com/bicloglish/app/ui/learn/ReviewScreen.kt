package com.bicloglish.app.ui.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.data.StudySettings
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.ui.components.ScreenScaffold
import com.bicloglish.app.ui.components.SpeakButton
import com.bicloglish.app.ui.theme.languageColor
import com.bicloglish.core.learn.FlashcardDirection
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.NewCardSource
import com.bicloglish.core.learn.AnswerCheck
import com.bicloglish.core.learn.AnswerMode
import com.bicloglish.core.learn.AnswerVerdict
import com.bicloglish.core.study.Grade
import com.bicloglish.core.study.ReviewState
import com.bicloglish.core.study.SrsScheduler
import kotlin.math.roundToInt

@Composable
fun ReviewScreen(
    onBack: () -> Unit,
    onPracticeDeck: (Deck) -> Unit,
    viewModel: ReviewViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val states by viewModel.states.collectAsStateWithLifecycle()
    val learningCount by viewModel.learningCount.collectAsStateWithLifecycle()
    val practiceAll = { onPracticeDeck(viewModel.deck) }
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
                    learningCount = learningCount,
                    onSettingsChange = viewModel::updateSettings,
                    onStart = viewModel::start,
                    onPracticeAll = practiceAll,
                )
                session.isFinished -> ReviewDone(
                    reviewed = session.reviewed,
                    deck = viewModel.deck,
                    learningCount = learningCount,
                    onPracticeAll = practiceAll,
                    onDone = viewModel::endSession,
                )
                else -> ReviewCard(
                    session = session,
                    direction = settings.direction,
                    answerMode = settings.answerMode,
                    onTypedChange = viewModel::onTypedChange,
                    onCheck = viewModel::checkTyped,
                    onGiveUp = viewModel::giveUp,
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
    learningCount: Int,
    onSettingsChange: ((StudySettings) -> StudySettings) -> Unit,
    onStart: () -> Unit,
    onPracticeAll: () -> Unit,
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
        PracticeAllButton(deck, learningCount, onPracticeAll)

        Text("New words per day: ${settings.newPerDay}", style = MaterialTheme.typography.titleSmall)
        Slider(
            value = settings.newPerDay.toFloat(),
            onValueChange = { v -> onSettingsChange { it.copy(newPerDay = v.roundToInt()) } },
            valueRange = 0f..30f,
            steps = 5,
        )

        Text("Answer by", style = MaterialTheme.typography.titleSmall)
        AnswerMode.entries.forEach { mode ->
            FilterChip(
                selected = settings.answerMode == mode,
                onClick = { onSettingsChange { it.copy(answerMode = mode) } },
                label = { Text(mode.label) },
            )
        }
        Text(settings.answerMode.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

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
            "Typing: the app marks your answer and suggests a grade; tap a different one if your answer was a fair synonym. " +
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
    answerMode: AnswerMode,
    onTypedChange: (String) -> Unit,
    onCheck: () -> Unit,
    onGiveUp: () -> Unit,
    state: ReviewState?,
    today: Long,
    onReveal: () -> Unit,
    onGrade: (Grade) -> Unit,
) {
    val entry = session.current ?: return
    val typing = answerMode == AnswerMode.TYPE
    val suggested = session.check?.verdict?.suggestedGrade
    // imePadding lifts the answer box above the keyboard; the card (weight 1) shrinks to make room.
    Column(Modifier.fillMaxSize().imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LinearProgressIndicator(
            progress = { if (session.total == 0) 1f else (session.total - session.queue.size).coerceAtLeast(0).toFloat() / session.total },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "${session.queue.size} left" + if (entry.id in session.newIds && state == null) " · new word" else "",
            style = MaterialTheme.typography.bodySmall,
        )
        Card(
            onClick = { if (!typing) onReveal() },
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
                SpeakButton(entry.text(direction.prompt), direction.prompt)
                Spacer(Modifier.height(28.dp))
                if (session.revealed) {
                    session.check?.let { VerdictBanner(it) }
                    Spacer(Modifier.height(8.dp))
                    Text(direction.answer.displayName, style = MaterialTheme.typography.labelLarge, color = languageColor(direction.answer))
                    Text(
                        entry.text(direction.answer),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = languageColor(direction.answer),
                        textAlign = TextAlign.Center,
                    )
                    SpeakButton(entry.text(direction.answer), direction.answer)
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
                } else if (!typing) {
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
                    // In typing mode the mark suggests a grade; the others stay available but dimmed.
                    val dim = suggested != null && grade != suggested
                    val shown = if (dim) ButtonDefaults.buttonColors(
                        containerColor = colors.containerColor.copy(alpha = 0.35f),
                        contentColor = colors.contentColor,
                    ) else colors
                    Button(onClick = { onGrade(grade) }, colors = shown, modifier = Modifier.weight(1f)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(grade.label, maxLines = 1)
                            Text(SrsScheduler.previewLabel(state, grade, today), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        } else if (typing) {
            TypedAnswerInput(
                key = entry.id,
                text = session.typed,
                answerLanguage = direction.answer.displayName,
                onTextChange = onTypedChange,
                onCheck = onCheck,
                onGiveUp = onGiveUp,
            )
        } else {
            Button(onClick = onReveal, modifier = Modifier.fillMaxWidth()) { Text("Show answer") }
        }
    }
}

@Composable
private fun TypedAnswerInput(
    key: String,
    text: String,
    answerLanguage: String,
    onTextChange: (String) -> Unit,
    onCheck: () -> Unit,
    onGiveUp: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(key) { runCatching { focus.requestFocus() } }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            label = { Text("Type the $answerLanguage") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onCheck() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onGiveUp, modifier = Modifier.weight(1f)) { Text("I don't know") }
            Button(onClick = onCheck, enabled = text.isNotBlank(), modifier = Modifier.weight(1f)) { Text("Check") }
        }
    }
}

@Composable
private fun VerdictBanner(check: AnswerCheck) {
    val (label, color) = when (check.verdict) {
        AnswerVerdict.CORRECT -> "✓ Correct" to Color(0xFF2E7D32)
        AnswerVerdict.CLOSE -> "≈ Almost: check the spelling" to Color(0xFFB26A00)
        AnswerVerdict.WRONG -> (if (check.typed.isBlank()) "✗ Not this time" else "✗ Not quite") to MaterialTheme.colorScheme.error
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = color, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (check.typed.isNotBlank() && check.verdict != AnswerVerdict.CORRECT) {
            Text("You typed: ${check.typed}", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun PracticeAllButton(deck: Deck, learningCount: Int, onClick: () -> Unit) {
    if (learningCount == 0) return
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text("Practise my whole ${deck.label} deck ($learningCount words)")
    }
}

@Composable
private fun ReviewDone(reviewed: Int, deck: Deck, learningCount: Int, onPracticeAll: () -> Unit, onDone: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Done for now", style = MaterialTheme.typography.headlineMedium)
        Text("$reviewed reviews. Come back tomorrow: the words you found hard will be waiting.", textAlign = TextAlign.Center)
        Text(
            "Want more today? Practise your deck, hardest words first. It counts toward your streak.",
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall,
        )
        PracticeAllButton(deck, learningCount, onPracticeAll)
        TextButton(onClick = onDone) { Text("Back") }
    }
}
