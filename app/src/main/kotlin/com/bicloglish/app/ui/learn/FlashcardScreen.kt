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
import com.bicloglish.app.ui.components.CardUsageExample
import com.bicloglish.app.ui.components.CompactBreakdown
import com.bicloglish.app.ui.components.MemoryHookLine
import com.bicloglish.core.study.ReviewState
import com.bicloglish.core.study.StudyStep
import com.bicloglish.core.morphology.WordBreakdown
import com.bicloglish.app.ui.components.SimpleDropdown
import com.bicloglish.app.ui.theme.languageColor
import com.bicloglish.core.learn.FlashcardDirection
import com.bicloglish.core.learn.AnswerMode
import com.bicloglish.core.learn.AnswerVerdict
import com.bicloglish.app.ui.fx.pulse
import androidx.compose.foundation.layout.imePadding
import com.bicloglish.core.model.Category
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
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
    val troublingCounts by viewModel.troublingCounts.collectAsStateWithLifecycle()
    val states by viewModel.states.collectAsStateWithLifecycle()
    val hooks by viewModel.hooks.collectAsStateWithLifecycle()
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
                    troublingCounts = troublingCounts,
                    onOptionsChange = viewModel::updateOptions,
                    onStart = viewModel::start,
                )
                session.total == 0 -> Finished(
                    title = "No cards",
                    message = when (state.options.pool) {
                        PracticePool.LEARNING ->
                            "No ${state.options.direction.deck.label} words in your review deck yet. Do a review first to start learning some."
                        PracticePool.TROUBLING ->
                            "No ${state.options.direction.deck.label} words you keep missing. Nice. Practise the whole deck instead."
                        else -> "This deck is empty. Pick another topic, or save some words first."
                    },
                    onDone = viewModel::endSession,
                )
                session.isFinished -> {
                    val results = state.results
                    if (results == null) {
                        Finished(
                            title = "Done!",
                            message = "You got all ${session.total} words in ${session.sitting.answered} steps.",
                            onDone = viewModel::endSession,
                        )
                    } else {
                        SessionResults(run = results, progress = profile?.level, onContinue = viewModel::endSession)
                    }
                }
                else -> {
                    val entry = session.current!!
                    val deck = state.options.direction.deck
                    val combo = run?.combo ?: 0
                    when (session.step) {
                        StudyStep.MEET, StudyStep.RESCUE -> StudyWordStep(
                            session = session,
                            entry = entry,
                            deck = deck,
                            rescue = session.step == StudyStep.RESCUE,
                            state = states?.get(ReviewState.keyOf(deck, entry.id)),
                            breakdowns = viewModel.breakdowns(entry),
                            sentences = viewModel.sentences(entry),
                            onSkip = { viewModel.skipWord(entry.id) },
                            hook = hooks[entry.id],
                            combo = combo,
                            level = profile?.level,
                            onSaveHook = { viewModel.saveHook(entry.id, it) },
                            onDone = { viewModel.studied(entry.id) },
                        )
                        StudyStep.CHOOSE -> session.choice?.let { choice ->
                            ChoiceStep(
                                session = session,
                                entry = entry,
                                deck = deck,
                                direction = state.options.direction,
                                choice = choice,
                                picked = session.picked,
                                combo = combo,
                                level = profile?.level,
                                onPick = viewModel::pick,
                                onContinue = viewModel::continueAfterChoice,
                            )
                        }
                        StudyStep.RECALL, StudyStep.CONTEXT, null -> CardRound(
                            session = session,
                            deck = deck,
                            combo = combo,
                            level = profile?.level,
                            direction = state.options.direction,
                            // The sentence step is always typed: it's the harder test.
                            typing = session.cloze != null || state.options.answerMode == AnswerMode.TYPE,
                            onReveal = viewModel::reveal,
                            onTypedChange = viewModel::onTypedChange,
                            onCheck = viewModel::checkTyped,
                            onGiveUp = viewModel::giveUp,
                            onHint = viewModel::hint,
                            onKnown = viewModel::markKnown,
                            onAgain = viewModel::markAgain,
                            breakdown = viewModel.breakdowns(entry).firstOrNull(),
                            hook = hooks[entry.id],
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeckSetup(
    options: DeckOptions,
    categories: List<Category>,
    learningCounts: Map<Deck, Int>,
    troublingCounts: Map<Deck, Int>,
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

        Text("Answer by", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AnswerMode.entries.forEach { mode ->
                FilterChip(
                    selected = options.answerMode == mode,
                    onClick = { onOptionsChange { it.copy(answerMode = mode) } },
                    label = { Text(mode.label) },
                )
            }
        }
        Text(options.answerMode.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Text("Practise", style = MaterialTheme.typography.titleSmall)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PracticePool.entries.forEach { pool ->
                val deck = options.direction.deck
                val label = when (pool) {
                    PracticePool.LEARNING -> "${pool.label}: ${learningCounts[deck] ?: 0} ${deck.label}"
                    PracticePool.TROUBLING -> "${pool.label}: ${troublingCounts[deck] ?: 0} ${deck.label}"
                    else -> pool.label
                }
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
            PracticePool.TROUBLING -> Text(
                "Only the words on your problem list, worst first. They leave it as you recall them in reviews. Each gets the full treatment: " +
                    "study it, pick it from four, then type it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            "Practice works like a review: words you keep missing are studied first, troubling words are picked " +
                "from four before you type them, well-known ones go in a sentence, and a miss comes back a few cards later. " +
                "Typed answers count toward that language's daily goal and streak, but practice never changes your " +
                "review schedule, miss counts or word difficulty.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CardRound(
    session: StudyRound,
    deck: Deck,
    combo: Int,
    level: LevelProgress?,
    direction: FlashcardDirection,
    typing: Boolean,
    onReveal: () -> Unit,
    onTypedChange: (String) -> Unit,
    onCheck: () -> Unit,
    onGiveUp: () -> Unit,
    onHint: () -> Unit,
    onKnown: () -> Unit,
    onAgain: () -> Unit,
    breakdown: WordBreakdown?,
    hook: String?,
) {
    val entry = session.current ?: return
    val cloze = session.cloze
    val answerLanguage = if (cloze != null) deck.language else direction.answer
    val confusedWith = session.confusedWith
    val fx = LocalFx.current
    var misses by remember { mutableIntStateOf(0) }
    val check = session.check
    VerdictEffects(check) { misses++ }
    // A typed answer suggests the button: right or close counts as known.
    val suggestKnown = check?.verdict?.let { it != AnswerVerdict.WRONG }
    // imePadding lifts the answer box above the keyboard; the card (weight 1) shrinks to make room.
    Column(Modifier.fillMaxSize().imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ReviewProgressHeader(session, deck, combo, level)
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
                        Text("FILL IN THE ${deck.label.uppercase()} WORD", style = labelCaps(13), color = languageColor(deck.language))
                        Spacer(Modifier.height(8.dp))
                        Text("${cloze.before}_____${cloze.after}", style = MaterialTheme.typography.headlineSmall, color = Arcade.Text, textAlign = TextAlign.Center)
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
                    Text(
                        cloze?.translation ?: entry.card(direction.prompt),
                        style = MaterialTheme.typography.titleMedium,
                        color = Arcade.TextDim,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    check?.let { VerdictBanner(it) }
                    confusedWith?.let { ConfusionNote(it, answerLanguage) }
                    Spacer(Modifier.height(8.dp))
                    Text(answerLanguage.displayName.uppercase(), style = labelCaps(13), color = languageColor(answerLanguage))
                    Text(cloze?.answer ?: entry.card(direction.answer), style = WordStyle, color = Arcade.Text, textAlign = TextAlign.Center)
                    SpeakButton(cloze?.answer ?: entry.card(direction.answer), answerLanguage)
                    breakdown?.let {
                        Spacer(Modifier.height(6.dp))
                        CompactBreakdown(it)
                    }
                    cloze?.let { CompletedSentence(it, languageColor(deck.language)) }
                    MemoryHookLine(hook, Modifier.padding(top = 8.dp))
                    if (cloze == null) {
                        entry.exampleFor(direction.prompt, direction.answer)?.let {
                            Spacer(Modifier.height(10.dp))
                            CardUsageExample(it)
                        }
                    }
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
                        // A wrong typed answer already buzzed when it was checked.
                        if (check == null) {
                            fx.feedback?.play(Cue.WRONG)
                            fx.burst(BurstPreset.MISS, palette = Arcade.missPalette)
                            misses++
                        }
                        onAgain()
                    },
                    // After a typed answer the suggested button is filled; the other stays readable but neutral.
                    color = if (suggestKnown == true) Arcade.SurfaceHigh else Arcade.Danger,
                    contentColor = if (suggestKnown == true) Arcade.Danger else null,
                    cue = null,
                    modifier = Modifier.weight(1f).pulse(suggestKnown == false, 0.04f, 800),
                ) { Text("Again") }
                GameButton(
                    onClick = onKnown,
                    enabled = !session.gaveUp,
                    color = if (suggestKnown == false) Arcade.SurfaceHigh else Arcade.Success,
                    contentColor = if (suggestKnown == false) Arcade.Success else null,
                    cue = null,
                    modifier = Modifier.weight(1f).pulse(suggestKnown == true, 0.04f, 800),
                ) {
                    Text("Got it")
                }
            }
        } else if (typing) {
            TypedAnswerInput(
                key = "${entry.id}-${session.sitting.answered}",
                text = session.typed,
                answerLanguage = answerLanguage.displayName,
                onTextChange = onTypedChange,
                onCheck = onCheck,
                onGiveUp = onGiveUp,
            )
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
