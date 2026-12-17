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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.data.StudySettings
import com.bicloglish.app.game.Cue
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.ui.components.ScreenScaffold
import com.bicloglish.app.ui.components.SpeakButton
import com.bicloglish.app.ui.fx.BurstPreset
import com.bicloglish.app.ui.fx.FlipCard
import com.bicloglish.app.ui.fx.GameButton
import com.bicloglish.app.ui.fx.LocalFx
import com.bicloglish.app.ui.fx.pulse
import com.bicloglish.app.ui.game.ArcadePanel
import com.bicloglish.app.ui.game.GlowProgress
import com.bicloglish.app.ui.game.SessionHud
import com.bicloglish.app.ui.game.SessionResults
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.theme.displayStyle
import com.bicloglish.app.ui.theme.labelCaps
import com.bicloglish.app.ui.theme.WordStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import com.bicloglish.app.ui.theme.languageColor
import com.bicloglish.core.learn.AnswerCheck
import com.bicloglish.core.learn.AnswerMode
import com.bicloglish.core.learn.AnswerVerdict
import com.bicloglish.core.learn.FlashcardDirection
import com.bicloglish.core.model.Language
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.Grade
import com.bicloglish.core.study.NewCardSource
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
    val run by viewModel.run.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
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
                session.isFinished -> {
                    val results = state.results
                    if (results == null) {
                        CircularProgressIndicator(Modifier.align(Alignment.Center))
                    } else {
                        SessionResults(
                            run = results,
                            progress = profile?.level,
                            onContinue = viewModel::endSession,
                            extra = {
                                Text(
                                    "Come back tomorrow: the words you found hard will be waiting. Want more now? Practise your deck: it counts toward your streak.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Arcade.TextDim,
                                    textAlign = TextAlign.Center,
                                )
                                PracticeAllButton(viewModel.deck, learningCount, practiceAll)
                            },
                        )
                    }
                }
                else -> ReviewCard(
                    session = session,
                    deck = viewModel.deck,
                    direction = settings.direction,
                    answerMode = settings.answerMode,
                    combo = run?.combo ?: 0,
                    profileLevel = profile?.level,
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
    val color = languageColor(deck.language)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ArcadePanel(accent = color) {
            Text("TODAY'S RUN", style = labelCaps(13), color = color)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Column {
                    Text("$dueCount", style = displayStyle(46), color = Arcade.Text)
                    Text("to review", style = MaterialTheme.typography.labelLarge, color = Arcade.TextDim)
                }
                Column {
                    Text("$newCount", style = displayStyle(46), color = Arcade.Text)
                    Text("new words", style = MaterialTheme.typography.labelLarge, color = Arcade.TextDim)
                }
            }
        }
        val ready = dueCount + newCount > 0
        GameButton(
            onClick = onStart,
            color = color,
            enabled = ready,
            height = 64.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (ready) "Start review" else "All done for today", style = displayStyle(22))
        }
        PracticeAllButton(deck, learningCount, onPracticeAll)

        ArcadePanel {
            Text("New words per day: ${settings.newPerDay}", style = MaterialTheme.typography.titleSmall)
            Slider(
                value = settings.newPerDay.toFloat(),
                onValueChange = { v -> onSettingsChange { it.copy(newPerDay = v.roundToInt()) } },
                valueRange = 0f..30f,
                steps = 5,
            )
            Text("Answer by", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnswerMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.answerMode == mode,
                        onClick = { onSettingsChange { it.copy(answerMode = mode) } },
                        label = { Text(mode.label) },
                    )
                }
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
        }
        Text(
            "Typing: the app marks your answer and suggests a grade; tap a different one if your answer was a fair synonym. " +
                "Rate honestly: \"Again\" if you didn't know it, \"Hard\" if it took effort, \"Good\" if you knew it, " +
                "\"Easy\" if it was instant. Right answers in a row build a combo: 5 for ×1.5 XP, 10 for ×2, 20 for ×3.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ReviewCard(
    session: ReviewSession,
    deck: Deck,
    direction: FlashcardDirection,
    answerMode: AnswerMode,
    combo: Int,
    profileLevel: com.bicloglish.core.game.LevelProgress?,
    onTypedChange: (String) -> Unit,
    onCheck: () -> Unit,
    onGiveUp: () -> Unit,
    state: ReviewState?,
    today: Long,
    onReveal: () -> Unit,
    onGrade: (Grade) -> Unit,
) {
    val entry = session.current ?: return
    val fx = LocalFx.current
    val typing = answerMode == AnswerMode.TYPE
    val check = session.check
    val suggested = check?.verdict?.suggestedGrade
    var misses by remember { mutableIntStateOf(0) }

    // The moment you check a typed answer: instant sound and sparks, or a shake.
    LaunchedEffect(check) {
        when (check?.verdict) {
            AnswerVerdict.CORRECT -> {
                fx.feedback?.play(Cue.TYPED_CORRECT)
                fx.burst(BurstPreset.CORRECT, palette = Arcade.successPalette)
            }
            AnswerVerdict.CLOSE -> fx.feedback?.play(Cue.TICK)
            AnswerVerdict.WRONG -> {
                fx.feedback?.play(Cue.WRONG)
                fx.burst(BurstPreset.MISS, palette = Arcade.missPalette)
                fx.shake(0.2f)
                misses++
            }
            null -> Unit
        }
    }
    val grade: (Grade) -> Unit = { g ->
        if (g == Grade.AGAIN && check == null) {
            fx.feedback?.play(Cue.WRONG)
            fx.burst(BurstPreset.MISS, palette = Arcade.missPalette)
            misses++
        }
        onGrade(g)
    }

    // imePadding lifts the answer box above the keyboard; the card (weight 1) shrinks to make room.
    Column(Modifier.fillMaxSize().imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SessionHud(combo, profileLevel)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val done = (session.total - session.queue.size).coerceAtLeast(0)
            GlowProgress(if (session.total == 0) 1f else done.toFloat() / session.total, languageColor(deck.language), Modifier.weight(1f))
            Text("${session.queue.size} left", style = MaterialTheme.typography.labelLarge, color = Arcade.TextDim)
        }
        val isNew = entry.id in session.newIds && state == null
        key(entry.id) {
            FlipCard(
                revealed = session.revealed,
                accent = when (check?.verdict) {
                    AnswerVerdict.CORRECT -> Arcade.Success
                    AnswerVerdict.CLOSE -> Arcade.Gold
                    AnswerVerdict.WRONG -> Arcade.Danger
                    null -> languageColor(direction.prompt)
                },
                shakeKey = misses.takeIf { it > 0 },
                onClick = if (!typing && !session.revealed) onReveal else null,
                modifier = Modifier.fillMaxWidth().weight(1f),
                front = {
                    if (isNew) NewWordTag()
                    Text(direction.prompt.displayName.uppercase(), style = labelCaps(13), color = languageColor(direction.prompt))
                    Text(entry.text(direction.prompt), style = WordStyle, color = Arcade.Text, textAlign = TextAlign.Center)
                    SpeakButton(entry.text(direction.prompt), direction.prompt)
                    if (!typing) {
                        Spacer(Modifier.height(24.dp))
                        Text("Tap to flip", style = MaterialTheme.typography.labelMedium, color = Arcade.TextDim)
                    }
                },
                back = {
                    Text(entry.text(direction.prompt), style = MaterialTheme.typography.titleMedium, color = Arcade.TextDim, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    check?.let { VerdictBanner(it) }
                    Spacer(Modifier.height(8.dp))
                    Text(direction.answer.displayName.uppercase(), style = labelCaps(13), color = languageColor(direction.answer))
                    Text(
                        entry.text(direction.answer),
                        style = WordStyle,
                        color = Arcade.Text,
                        textAlign = TextAlign.Center,
                    )
                    SpeakButton(entry.text(direction.answer), direction.answer)
                    val third = Language.entries.firstOrNull { it != direction.prompt && it != direction.answer }
                    if (third != null && entry.text(third).isNotBlank()) {
                        Text("${third.displayName}: ${entry.text(third)}", style = MaterialTheme.typography.bodyLarge, color = Arcade.TextDim, textAlign = TextAlign.Center)
                    }
                    if (entry.exampleBikol.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(entry.exampleBikol, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                        Text(entry.exampleEnglish, style = MaterialTheme.typography.bodySmall, color = Arcade.TextDim, textAlign = TextAlign.Center)
                    }
                },
            )
        }
        if (session.revealed) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Grade.entries.forEach { g ->
                    val color = when (g) {
                        Grade.AGAIN -> Arcade.Danger
                        Grade.HARD -> Arcade.Orange
                        Grade.GOOD -> Arcade.Success
                        Grade.EASY -> Arcade.Primary
                    }
                    // Grades are neutral buttons with a coloured label; the one the typed answer
                    // suggests is filled in so it stands out, and the others stay fully readable.
                    val highlighted = g == suggested
                    GameButton(
                        onClick = { grade(g) },
                        color = if (highlighted) color else Arcade.SurfaceHigh,
                        contentColor = if (highlighted) null else color,
                        height = 60.dp,
                        cue = null,
                        modifier = Modifier.weight(1f).pulse(highlighted, 0.04f, 800),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(g.label, maxLines = 1, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Text(
                                SrsScheduler.previewLabel(state, g, today),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (highlighted) LocalContentColor.current else Arcade.TextDim,
                            )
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
            GameButton(onClick = onReveal, color = Arcade.Primary, modifier = Modifier.fillMaxWidth(), cue = Cue.FLIP) {
                Text("Show answer")
            }
        }
    }
}

@Composable
private fun NewWordTag() {
    Text(
        "NEW WORD",
        style = labelCaps(12),
        color = Arcade.Ink,
        modifier = Modifier
            .padding(bottom = 10.dp)
            .background(Arcade.Gold, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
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
            textStyle = MaterialTheme.typography.titleMedium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Arcade.Primary,
                unfocusedBorderColor = Arcade.Outline,
                focusedContainerColor = Arcade.Surface,
                unfocusedContainerColor = Arcade.Surface,
                focusedLabelColor = Arcade.Primary,
                unfocusedLabelColor = Arcade.TextDim,
            ),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) onCheck() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GameButton(onClick = onGiveUp, color = Arcade.SurfaceHigh, modifier = Modifier.weight(1f), cue = null) { Text("I don't know") }
            GameButton(onClick = onCheck, color = Arcade.Primary, enabled = text.isNotBlank(), modifier = Modifier.weight(1f), cue = null) {
                Text("Check")
            }
        }
    }
}

@Composable
private fun VerdictBanner(check: AnswerCheck) {
    val (label, color) = when (check.verdict) {
        AnswerVerdict.CORRECT -> "Correct!" to Arcade.Success
        AnswerVerdict.CLOSE -> "So close: check the spelling" to Arcade.Gold
        AnswerVerdict.WRONG -> (if (check.typed.isBlank()) "Not this time" else "Not quite") to Arcade.Danger
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = displayStyle(if (check.verdict == AnswerVerdict.CORRECT) 26 else 20), color = color, textAlign = TextAlign.Center)
        if (check.typed.isNotBlank() && check.verdict != AnswerVerdict.CORRECT) {
            Text("You typed: ${check.typed}", style = MaterialTheme.typography.bodyMedium, color = Arcade.TextDim, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun PracticeAllButton(deck: Deck, learningCount: Int, onClick: () -> Unit) {
    if (learningCount == 0) return
    GameButton(onClick = onClick, color = Arcade.SurfaceHigh, modifier = Modifier.fillMaxWidth()) {
        Text("Practise my whole ${deck.label} deck ($learningCount)")
    }
}
