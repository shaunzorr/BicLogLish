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
import com.bicloglish.app.ui.components.CardUsageExample
import com.bicloglish.app.ui.components.CompactBreakdown
import com.bicloglish.app.ui.components.MemoryHookLine
import com.bicloglish.core.morphology.WordBreakdown
import com.bicloglish.core.study.StudyStep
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
    onProblemWords: (Deck) -> Unit,
    onWordList: (Deck) -> Unit,
    viewModel: ReviewViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val states by viewModel.states.collectAsStateWithLifecycle()
    val learningCount by viewModel.learningCount.collectAsStateWithLifecycle()
    val run by viewModel.run.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val hooks by viewModel.hooks.collectAsStateWithLifecycle()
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
                    troublingCount = state.troublingCount,
                    onProblemWords = { onProblemWords(viewModel.deck) },
                    onWordList = { onWordList(viewModel.deck) },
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
                else -> {
                    val entry = session.current
                    val combo = run?.combo ?: 0
                    val cardState = entry?.let { states?.get(ReviewState.keyOf(viewModel.deck, it.id)) }
                    when (session.step) {
                        null -> Unit
                        StudyStep.MEET, StudyStep.RESCUE -> StudyWordStep(
                            session = session,
                            entry = entry!!,
                            deck = viewModel.deck,
                            rescue = session.step == StudyStep.RESCUE,
                            state = cardState,
                            breakdowns = viewModel.breakdowns(entry),
                            sentences = viewModel.sentences(entry),
                            onSkip = { viewModel.skipWord(entry.id) },
                            hook = hooks[entry.id],
                            combo = combo,
                            level = profile?.level,
                            onSaveHook = { viewModel.saveHook(entry.id, it) },
                            onDone = { viewModel.studied(entry.id) },
                        )
                        StudyStep.CHOOSE -> {
                            val choice = session.choice
                            if (choice != null) {
                                ChoiceStep(
                                    session = session,
                                    entry = entry!!,
                                    deck = viewModel.deck,
                                    direction = settings.direction,
                                    choice = choice,
                                    picked = session.picked,
                                    combo = combo,
                                    level = profile?.level,
                                    onPick = viewModel::pick,
                                    onContinue = viewModel::continueAfterChoice,
                                )
                            }
                        }
                        StudyStep.RECALL, StudyStep.CONTEXT -> ReviewCard(
                            session = session,
                            deck = viewModel.deck,
                            direction = settings.direction,
                            // The sentence step is always typed: it's the harder test.
                            answerMode = if (session.cloze != null) AnswerMode.TYPE else settings.answerMode,
                            combo = combo,
                            profileLevel = profile?.level,
                            breakdowns = entry?.let(viewModel::breakdowns).orEmpty(),
                            hook = entry?.let { hooks[it.id] },
                            retention = settings.retention,
                            onTypedChange = viewModel::onTypedChange,
                            onCheck = viewModel::checkTyped,
                            onGiveUp = viewModel::giveUp,
                            onHint = viewModel::hint,
                            state = cardState,
                            today = viewModel.today,
                            onReveal = viewModel::reveal,
                            onGrade = viewModel::grade,
                        )
                    }
                }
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
    troublingCount: Int,
    onProblemWords: () -> Unit,
    onWordList: () -> Unit,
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
        GameButton(onClick = onWordList, color = Arcade.SurfaceHigh, modifier = Modifier.fillMaxWidth()) {
            Text("See and edit my ${deck.label} words")
        }
        if (troublingCount > 0) {
            GameButton(onClick = onProblemWords, color = Arcade.SurfaceHigh, contentColor = Arcade.Danger, modifier = Modifier.fillMaxWidth()) {
                Text("$troublingCount ${if (troublingCount == 1) "word" else "words"} you keep missing: add hooks")
            }
        }
        ArcadePanel {
            Text("HOW A REVIEW WORKS", style = labelCaps(12), color = Arcade.TextDim)
            Text(
                "New words: study it, pick it from four, then type it twice, spaced out. Words you've seen before are tried cold first " +
                    "(there's a hint if you're stuck), because that's what makes them stick. Miss one and help comes straight away: " +
                    "four choices, or the full study card if it keeps failing. " +
                    "Words you know well get harder: type them into a sentence. Only typed answers move a word's schedule, " +
                    "which is set by FSRS: each word comes back right before you'd likely forget it. " +
                    "Type one word for another and the pair goes to Confused pairs.",
                style = MaterialTheme.typography.bodySmall,
                color = Arcade.TextDim,
            )
        }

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

            Text("How well to know words when they come back", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SrsScheduler.RETENTION_CHOICES.forEach { r ->
                    FilterChip(
                        selected = kotlin.math.abs(settings.retention - r) < 0.001,
                        onClick = { onSettingsChange { it.copy(retention = r) } },
                        label = { Text("${(r * 100).roundToInt()}%") },
                    )
                }
            }
            Text(
                "The scheduler (FSRS) brings each word back when your chance of remembering it drops to this. " +
                    "90% is the sweet spot; 95% means a lot more reviews for a little more certainty.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    session: StudyRound,
    deck: Deck,
    direction: FlashcardDirection,
    answerMode: AnswerMode,
    combo: Int,
    profileLevel: com.bicloglish.core.game.LevelProgress?,
    breakdowns: List<WordBreakdown>,
    hook: String?,
    retention: Double,
    onTypedChange: (String) -> Unit,
    onCheck: () -> Unit,
    onGiveUp: () -> Unit,
    onHint: () -> Unit,
    state: ReviewState?,
    today: Long,
    onReveal: () -> Unit,
    onGrade: (Grade) -> Unit,
) {
    val entry = session.current ?: return
    val fx = LocalFx.current
    val typing = answerMode == AnswerMode.TYPE
    val check = session.check
    val suggested = check?.verdict?.suggestedGrade?.let { if (session.hinted && it > Grade.HARD) Grade.HARD else it }
    // A helped recall can't count as known, and "I don't know" is a miss.
    fun allowed(g: Grade) = when {
        session.gaveUp -> g == Grade.AGAIN
        session.hinted -> g <= Grade.HARD
        else -> true
    }
    var misses by remember { mutableIntStateOf(0) }

    VerdictEffects(check) { misses++ }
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
        ReviewProgressHeader(session, deck, combo, profileLevel)
        val cloze = session.cloze
        key(entry.id, session.sitting.answered) {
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
                    if (cloze != null) {
                        // Harder test for a word you know well: produce it inside a real sentence.
                        Text("FILL IN THE ${deck.label.uppercase()} WORD", style = labelCaps(13), color = languageColor(deck.language))
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "${cloze.before}_____${cloze.after}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Arcade.Text,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(cloze.translation, style = MaterialTheme.typography.bodyLarge, color = Arcade.TextDim, textAlign = TextAlign.Center)
                        Text("(${entry.card(Language.ENGLISH)})", style = MaterialTheme.typography.bodySmall, color = Arcade.TextDim, textAlign = TextAlign.Center)
                    } else {
                        Text(direction.prompt.displayName.uppercase(), style = labelCaps(13), color = languageColor(direction.prompt))
                        Text(entry.card(direction.prompt), style = WordStyle, color = Arcade.Text, textAlign = TextAlign.Center)
                        SpeakButton(entry.card(direction.prompt), direction.prompt)
                    }
                    Spacer(Modifier.height(12.dp))
                    RecallHint(session.hinted, StudyRounds.hint(session, entry, direction.answer), hook, onHint)
                    if (!typing) {
                        Spacer(Modifier.height(24.dp))
                        Text("Tap to flip", style = MaterialTheme.typography.labelMedium, color = Arcade.TextDim)
                    }
                },
                back = {
                    val answerLanguage = if (cloze != null) deck.language else direction.answer
                    Text(
                        if (cloze != null) cloze.translation else entry.card(direction.prompt),
                        style = MaterialTheme.typography.titleMedium,
                        color = Arcade.TextDim,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    check?.let { VerdictBanner(it) }
                    session.confusedWith?.let { ConfusionNote(it, answerLanguage) }
                    Spacer(Modifier.height(8.dp))
                    Text(answerLanguage.displayName.uppercase(), style = labelCaps(13), color = languageColor(answerLanguage))
                    Text(
                        cloze?.answer ?: entry.card(direction.answer),
                        style = WordStyle,
                        color = Arcade.Text,
                        textAlign = TextAlign.Center,
                    )
                    SpeakButton(cloze?.answer ?: entry.card(direction.answer), answerLanguage)
                    breakdowns.firstOrNull()?.let {
                        Spacer(Modifier.height(6.dp))
                        CompactBreakdown(it)
                    }
                    cloze?.let { CompletedSentence(it, languageColor(deck.language)) }
                    MemoryHookLine(hook, Modifier.padding(top = 8.dp))
                    val third = Language.entries.firstOrNull { it != direction.prompt && it != direction.answer }
                    if (third != null && entry.card(third).isNotBlank()) {
                        Text("${third.displayName}: ${entry.card(third)}", style = MaterialTheme.typography.bodyLarge, color = Arcade.TextDim, textAlign = TextAlign.Center)
                    }
                    if (cloze == null) {
                        entry.exampleFor(direction.prompt, direction.answer)?.let {
                            Spacer(Modifier.height(10.dp))
                            CardUsageExample(it)
                        }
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
                        enabled = allowed(g),
                        color = if (highlighted) color else Arcade.SurfaceHigh,
                        contentColor = if (highlighted) null else color,
                        height = 60.dp,
                        cue = null,
                        modifier = Modifier.weight(1f).pulse(highlighted, 0.04f, 800),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(g.label, maxLines = 1, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Text(
                                SrsScheduler.previewLabel(state, g, today, retention),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (highlighted) LocalContentColor.current else Arcade.TextDim,
                            )
                        }
                    }
                }
            }
        } else if (typing) {
            TypedAnswerInput(
                key = entry.id + session.step,
                text = session.typed,
                answerLanguage = if (cloze != null) deck.label else direction.answer.displayName,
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
private fun PracticeAllButton(deck: Deck, learningCount: Int, onClick: () -> Unit) {
    if (learningCount == 0) return
    GameButton(onClick = onClick, color = Arcade.SurfaceHigh, modifier = Modifier.fillMaxWidth()) {
        Text("Practise my whole ${deck.label} deck ($learningCount)")
    }
}
