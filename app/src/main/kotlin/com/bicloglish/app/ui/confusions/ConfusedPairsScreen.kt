package com.bicloglish.app.ui.confusions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.game.Cue
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.ui.components.CompactBreakdown
import com.bicloglish.app.ui.components.EmptyState
import com.bicloglish.app.ui.components.ScreenScaffold
import com.bicloglish.app.ui.components.SpeakButton
import com.bicloglish.app.ui.fx.BurstPreset
import com.bicloglish.app.ui.fx.GameButton
import com.bicloglish.app.ui.fx.LocalFx
import com.bicloglish.app.ui.game.ArcadePanel
import com.bicloglish.app.ui.game.GlowProgress
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.theme.WordStyle
import com.bicloglish.app.ui.theme.displayStyle
import com.bicloglish.app.ui.theme.labelCaps
import com.bicloglish.app.ui.theme.languageColor
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.study.Deck
import kotlinx.coroutines.delay

@Composable
fun ConfusedPairsScreen(
    onBack: () -> Unit,
    viewModel: ConfusedPairsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val drill by viewModel.drill.collectAsStateWithLifecycle()
    val hooks by viewModel.hooks.collectAsStateWithLifecycle()
    val current = drill
    ScreenScaffold(
        title = if (current == null) "Confused pairs" else "Tell them apart",
        onBack = { if (current != null) viewModel.closeDrill() else onBack() },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            when {
                current == null -> PairList(state, viewModel::selectDeck, viewModel::startDrill, viewModel::dismiss)
                current.index < 0 -> ContrastCard(
                    item = current.item,
                    hooks = hooks,
                    breakdown = viewModel::breakdown,
                    onStart = viewModel::beginQuestions,
                )
                current.isFinished -> DrillResult(current, onAgain = { viewModel.startDrill(current.item) }, onDone = viewModel::closeDrill)
                else -> DrillQuestionCard(current, onPick = viewModel::pick, onNext = viewModel::next)
            }
        }
    }
}

@Composable
private fun PairList(
    state: ConfusedPairsUiState,
    onDeck: (Deck) -> Unit,
    onDrill: (PairItem) -> Unit,
    onDismiss: (PairItem) -> Unit,
) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Deck.entries.forEach { d -> FilterChip(selected = state.deck == d, onClick = { onDeck(d) }, label = { Text(d.label) }) }
            }
        }
        item {
            Text(
                "Words you mix up, drilled side by side: see them together, spot the difference, then quick " +
                    "\"which one is it?\" questions about both. A pair is added when you type one word for the other.",
                style = MaterialTheme.typography.bodySmall,
                color = Arcade.TextDim,
            )
        }
        if (!state.loading && state.mixUps.isEmpty() && state.lookAlikes.isEmpty()) {
            item { EmptyState("No pairs yet", "When you type one ${state.deck.label} word for another in a review, the pair shows up here.") }
        }
        if (state.mixUps.isNotEmpty()) {
            item { Text("MIXED UP IN YOUR ANSWERS", style = labelCaps(12), color = Arcade.TextDim) }
            items(state.mixUps, key = { it.id }) { item -> PairRow(item, onDrill, onDismiss) }
        }
        if (state.lookAlikes.isNotEmpty()) {
            item {
                Text("LOOK-ALIKES IN YOUR DECK", style = labelCaps(12), color = Arcade.TextDim, modifier = Modifier.padding(top = 8.dp))
            }
            items(state.lookAlikes, key = { it.id }) { item -> PairRow(item, onDrill, onDismiss) }
        }
    }
}

@Composable
private fun PairRow(item: PairItem, onDrill: (PairItem) -> Unit, onDismiss: (PairItem) -> Unit) {
    val language = item.deck.language
    val color = languageColor(language)
    val (ha, hb) = highlightDifference(item.a.text(language), item.b.text(language), color)
    ArcadePanel(accent = if (item.pair != null && !item.pair.isSorted) Arcade.Orange else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(ha, style = MaterialTheme.typography.titleMedium)
                Text(shortMeaning(item.a), style = MaterialTheme.typography.bodySmall, color = Arcade.TextDim)
                Spacer(Modifier.height(4.dp))
                Text(hb, style = MaterialTheme.typography.titleMedium)
                Text(shortMeaning(item.b), style = MaterialTheme.typography.bodySmall, color = Arcade.TextDim)
            }
            GameButton(onClick = { onDrill(item) }, color = color, height = 48.dp, modifier = Modifier.testTag("drill-${item.id}")) {
                Text("Drill")
            }
        }
        val pair = item.pair
        if (pair != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    buildString {
                        append("Mixed up ${pair.count}×")
                        if (pair.lastTotal > 0) append(" · last drill ${pair.lastScore}/${pair.lastTotal}")
                        if (pair.isSorted) append(" · sorted ✓")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (pair.isSorted) Arcade.Success else Arcade.TextDim,
                    modifier = Modifier.weight(1f),
                )
                if (pair.isSorted) TextButton(onClick = { onDismiss(item) }) { Text("Remove") }
            }
        }
    }
}

/** The two words next to each other, differences highlighted, with meaning, sound, how they're built and your hooks. */
@Composable
private fun ContrastCard(item: PairItem, hooks: Map<String, String>, breakdown: (Entry) -> com.bicloglish.core.morphology.WordBreakdown?, onStart: () -> Unit) {
    val language = item.deck.language
    val color = languageColor(language)
    val (ha, hb) = highlightDifference(item.a.text(language), item.b.text(language), color)
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("SPOT THE DIFFERENCE", style = labelCaps(13), color = Arcade.Orange)
            Text(
                "Look at the letters that differ (in orange) and say both words out loud. Then a few quick questions.",
                style = MaterialTheme.typography.bodySmall,
                color = Arcade.TextDim,
            )
            listOf(item.a to ha, item.b to hb).forEach { (entry, highlighted) ->
                ArcadePanel(accent = color) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(highlighted, style = WordStyle, modifier = Modifier.weight(1f, fill = false))
                        SpeakButton(entry.text(language), language)
                    }
                    Text(entry.english, style = MaterialTheme.typography.titleMedium, color = Arcade.Text)
                    breakdown(entry)?.let { CompactBreakdown(it, Modifier.fillMaxWidth()) }
                    entry.example(language)?.let {
                        Text(it.text, style = MaterialTheme.typography.bodyMedium, color = color, fontStyle = FontStyle.Italic)
                        if (it.english.isNotBlank()) Text(it.english, style = MaterialTheme.typography.bodySmall, color = Arcade.TextDim)
                    }
                    hooks[entry.id]?.let { Text("Hook: $it", style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = Arcade.Text) }
                }
            }
        }
        GameButton(onClick = onStart, color = color, modifier = Modifier.fillMaxWidth(), cue = Cue.FLIP) {
            Text("I see the difference: test me", style = displayStyle(18))
        }
    }
}

@Composable
private fun DrillQuestionCard(drill: DrillState, onPick: (Int) -> Unit, onNext: () -> Unit) {
    val q = drill.question ?: return
    val fx = LocalFx.current
    val picked = drill.picked
    LaunchedEffect(drill.index, picked) {
        if (picked == null) return@LaunchedEffect
        if (picked == q.correct) {
            fx.feedback?.play(Cue.TYPED_CORRECT)
            fx.burst(BurstPreset.CORRECT, palette = Arcade.successPalette)
            delay(650)
            onNext()
        } else {
            fx.feedback?.play(Cue.WRONG)
            fx.shake(0.2f)
        }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlowProgress(drill.index.toFloat() / drill.questions.size, languageColor(drill.item.deck.language), Modifier.weight(1f))
            Text("${drill.index + 1}/${drill.questions.size}", style = MaterialTheme.typography.labelLarge, color = Arcade.TextDim)
        }
        ArcadePanel(accent = languageColor(q.promptLanguage), modifier = Modifier.weight(1f)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Spacer(Modifier.height(16.dp))
                Text(
                    if (q.promptLanguage == Language.ENGLISH) "WHICH ONE MEANS" else "WHAT DOES THIS MEAN?",
                    style = labelCaps(13),
                    color = Arcade.TextDim,
                )
                Text(q.prompt, style = WordStyle, color = Arcade.Text, textAlign = TextAlign.Center)
                if (q.promptLanguage != Language.ENGLISH) SpeakButton(q.prompt, q.promptLanguage)
            }
        }
        q.options.forEachIndexed { i, option ->
            val color = when {
                picked == null -> Arcade.SurfaceHigh
                i == q.correct -> Arcade.Success
                i == picked -> Arcade.Danger
                else -> Arcade.Surface
            }
            GameButton(
                onClick = { onPick(i) },
                color = color,
                contentColor = if (picked == null) languageColor(q.optionLanguage) else null,
                cue = null,
                height = 64.dp,
                modifier = Modifier.fillMaxWidth().testTag("option-$i"),
            ) {
                Text(option, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center)
            }
        }
        if (picked != null && picked != q.correct) {
            GameButton(onClick = onNext, color = Arcade.Primary, modifier = Modifier.fillMaxWidth()) { Text("Next") }
        }
    }
}

@Composable
private fun DrillResult(drill: DrillState, onAgain: () -> Unit, onDone: () -> Unit) {
    val perfect = drill.score == drill.questions.size
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text("${drill.score}/${drill.questions.size}", style = displayStyle(56), color = if (perfect) Arcade.Success else Arcade.Text)
        Text(
            if (perfect) "Sorted. If you mix them up again in a review, they'll be back here."
            else "Not quite there. Look at the difference once more and go again: a second round right away is what fixes it.",
            style = MaterialTheme.typography.bodyLarge,
            color = Arcade.TextDim,
            textAlign = TextAlign.Center,
        )
        GameButton(onClick = onAgain, color = if (perfect) Arcade.SurfaceHigh else Arcade.Primary, modifier = Modifier.fillMaxWidth()) {
            Text("Drill again")
        }
        GameButton(onClick = onDone, color = if (perfect) Arcade.Primary else Arcade.SurfaceHigh, modifier = Modifier.fillMaxWidth()) {
            Text("Back to pairs")
        }
    }
}

private fun shortMeaning(e: Entry) = e.english.split(" / ", ";").first().trim()

/**
 * Both words with the letters that differ in orange: what's the same at the start and end stays in the
 * language colour, so bili / bilis shows just the final s.
 */
internal fun highlightDifference(a: String, b: String, base: androidx.compose.ui.graphics.Color): Pair<AnnotatedString, AnnotatedString> {
    val x = a.substringBefore('/').trim()
    val y = b.substringBefore('/').trim()
    var prefix = 0
    while (prefix < x.length && prefix < y.length && x[prefix].lowercaseChar() == y[prefix].lowercaseChar()) prefix++
    var suffix = 0
    while (suffix < x.length - prefix && suffix < y.length - prefix &&
        x[x.length - 1 - suffix].lowercaseChar() == y[y.length - 1 - suffix].lowercaseChar()
    ) suffix++
    fun styled(s: String) = buildAnnotatedString {
        withStyle(SpanStyle(color = base, fontWeight = FontWeight.Bold)) { append(s.substring(0, prefix)) }
        withStyle(SpanStyle(color = Arcade.Orange, fontWeight = FontWeight.Black)) { append(s.substring(prefix, s.length - suffix)) }
        withStyle(SpanStyle(color = base, fontWeight = FontWeight.Bold)) { append(s.substring(s.length - suffix)) }
    }
    return styled(x) to styled(y)
}
