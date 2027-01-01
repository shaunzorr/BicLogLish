package com.bicloglish.app.ui.learn

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bicloglish.app.game.Cue
import com.bicloglish.app.ui.components.MemoryHookEditor
import com.bicloglish.app.ui.components.LocalSpeaker
import com.bicloglish.app.ui.components.SpeakButton
import com.bicloglish.app.ui.components.UsageExampleBlock
import com.bicloglish.app.ui.components.WordBreakdownBlock
import com.bicloglish.app.ui.fx.BurstPreset
import com.bicloglish.app.ui.fx.GameButton
import com.bicloglish.app.ui.fx.LocalFx
import com.bicloglish.app.ui.game.ArcadePanel
import com.bicloglish.app.ui.game.GlowProgress
import com.bicloglish.app.ui.game.SessionHud
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.theme.WordStyle
import com.bicloglish.app.ui.theme.displayStyle
import com.bicloglish.app.ui.theme.labelCaps
import com.bicloglish.app.ui.theme.languageColor
import com.bicloglish.core.game.LevelProgress
import com.bicloglish.core.learn.Choice
import com.bicloglish.core.learn.FlashcardDirection
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.model.UsageExample
import com.bicloglish.core.morphology.WordBreakdown
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.ReviewState
import kotlinx.coroutines.delay

// The review steps other than recall: studying a word (new or rescued) and picking it from four.

/** Combo / level bar and the sitting's progress, shared by every step. */
@Composable
internal fun ReviewProgressHeader(session: StudyRound, deck: Deck, combo: Int, level: LevelProgress?) {
    SessionHud(combo, level)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val done = (session.total - session.remaining).coerceAtLeast(0)
        GlowProgress(if (session.total == 0) 1f else done.toFloat() / session.total, languageColor(deck.language), Modifier.weight(1f))
        Text("${session.remaining} left", style = MaterialTheme.typography.labelLarge, color = Arcade.TextDim)
    }
}

/**
 * Study a word before being tested on it: the word with its sound, how it's built, a sentence that uses
 * it, and your memory hook. [rescue] is for a word you keep missing: it says so and opens the hook box.
 */
@Composable
internal fun StudyWordStep(
    session: StudyRound,
    entry: Entry,
    deck: Deck,
    rescue: Boolean,
    state: ReviewState?,
    breakdowns: List<WordBreakdown>,
    sentences: List<UsageExample>,
    onSkip: () -> Unit,
    hook: String?,
    combo: Int,
    level: LevelProgress?,
    onSaveHook: (String) -> Unit,
    onDone: () -> Unit,
) {
    val fx = LocalFx.current
    val language = deck.language
    val color = languageColor(language)
    val word = entry.card(language)
    val speaker = LocalSpeaker.current
    // Hearing a word while you first look at it ties the sound to the spelling. Silent if sounds are off.
    LaunchedEffect(entry.id, rescue) {
        if (fx.feedback?.settings?.value?.sound == true) speaker?.speak(word, language) {}
    }
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ReviewProgressHeader(session, deck, combo, level)
        Column(
            Modifier.weight(1f).verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LaunchedEffect(entry.id, rescue) { scroll.scrollTo(0) }
            ArcadePanel(accent = if (rescue) Arcade.Danger else color) {
                Text(
                    if (rescue) "YOU KEEP MISSING THIS ONE" else "NEW WORD: STUDY IT FIRST",
                    style = labelCaps(13),
                    color = if (rescue) Arcade.Danger else color,
                )
                if (rescue) {
                    Text(
                        (state?.misses?.takeIf { it > 1 }?.let { "Missed $it times. " } ?: "") + "Don't just look again: find the root, say it out loud, and give it a hook.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Arcade.TextDim,
                    )
                }
                Text(entry.card(Language.ENGLISH), style = MaterialTheme.typography.titleMedium, color = Arcade.TextDim)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(word, style = WordStyle, color = Arcade.Text, modifier = Modifier.weight(1f, fill = false))
                    SpeakButton(word, language)
                }
                Text("Say it out loud: saying a word helps you remember it.", style = MaterialTheme.typography.bodySmall, color = Arcade.TextDim)
                val other = if (language == Language.TAGALOG) Language.BIKOL else Language.TAGALOG
                if (entry.card(other).isNotBlank()) {
                    Text("${other.displayName}: ${entry.card(other)}", style = MaterialTheme.typography.bodyMedium, color = Arcade.TextDim)
                }
            }
            if (breakdowns.isNotEmpty()) {
                ArcadePanel {
                    Text("HOW IT'S BUILT", style = labelCaps(12), color = Arcade.TextDim)
                    breakdowns.forEachIndexed { i, b ->
                        if (i > 0) HorizontalDivider(color = Arcade.Outline)
                        WordBreakdownBlock(b)
                    }
                }
            }
            // A grammar word is learned from how it's used, so it gets more sentences.
            val shown = sentences.take(if (entry.isGrammarWord(language)) 4 else 2)
            if (shown.isNotEmpty()) {
                ArcadePanel {
                    Text(if (shown.size > 1) "IN SENTENCES" else "IN A SENTENCE", style = labelCaps(12), color = Arcade.TextDim)
                    shown.forEach { UsageExampleBlock(it) }
                }
            }
            ArcadePanel {
                key(entry.id) {
                    MemoryHookEditor(hook = hook, word = word.substringBefore('/').trim(), onSave = onSaveHook, emphasised = rescue)
                }
            }
            TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) {
                Text("Not useful to me: stop teaching this word", color = Arcade.TextDim)
            }
        }
        GameButton(onClick = onDone, color = color, modifier = Modifier.fillMaxWidth(), cue = Cue.FLIP) {
            Text("Got it: test me", style = displayStyle(18))
        }
    }
}

/**
 * Pick the answer from four: a stepping stone between studying a word and recalling it cold.
 * Right answers move on by themselves; after a wrong one the right answer stays up until "Next".
 */
@Composable
internal fun ChoiceStep(
    session: StudyRound,
    entry: Entry,
    deck: Deck,
    direction: FlashcardDirection,
    choice: Choice,
    picked: Int?,
    combo: Int,
    level: LevelProgress?,
    onPick: (Int) -> Unit,
    onContinue: () -> Unit,
) {
    val fx = LocalFx.current
    val correct = picked != null && picked == choice.correct
    LaunchedEffect(picked) {
        if (picked == null) return@LaunchedEffect
        if (picked == choice.correct) {
            fx.feedback?.play(Cue.TYPED_CORRECT)
            fx.burst(BurstPreset.CORRECT, palette = Arcade.successPalette)
            delay(700)
            onContinue()
        } else {
            fx.feedback?.play(Cue.WRONG)
            fx.shake(0.2f)
        }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ReviewProgressHeader(session, deck, combo, level)
        ArcadePanel(accent = languageColor(direction.prompt), modifier = Modifier.weight(1f)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Spacer(Modifier.height(12.dp))
                val cloze = session.cloze
                if (cloze != null) {
                    Text("WHICH ONE FITS?", style = labelCaps(13), color = languageColor(deck.language))
                    Text("${cloze.before}_____${cloze.after}", style = MaterialTheme.typography.headlineSmall, color = Arcade.Text, textAlign = TextAlign.Center)
                    Text(cloze.translation, style = MaterialTheme.typography.bodyLarge, color = Arcade.TextDim, textAlign = TextAlign.Center)
                } else {
                    Text(direction.prompt.displayName.uppercase(), style = labelCaps(13), color = languageColor(direction.prompt))
                    Text(entry.card(direction.prompt), style = WordStyle, color = Arcade.Text, textAlign = TextAlign.Center)
                    SpeakButton(entry.card(direction.prompt), direction.prompt)
                }
                Text(
                    "Pick the ${if (cloze != null) deck.label else direction.answer.displayName}",
                    style = MaterialTheme.typography.labelLarge,
                    color = Arcade.TextDim,
                )
            }
        }
        choice.options.forEachIndexed { i, option ->
            val isRight = i == choice.correct
            val color = when {
                picked == null -> Arcade.SurfaceHigh
                isRight -> Arcade.Success
                i == picked -> Arcade.Danger
                else -> Arcade.Surface
            }
            GameButton(
                onClick = { onPick(i) },
                color = color,
                contentColor = if (picked == null || (!isRight && i != picked)) Arcade.Text else null,
                enabled = picked == null || isRight || i == picked,
                cue = null,
                modifier = Modifier.fillMaxWidth().testTag("choice-$i"),
            ) {
                Text(option, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center)
            }
        }
        if (picked != null && !correct) {
            GameButton(onClick = onContinue, color = Arcade.Primary, modifier = Modifier.fillMaxWidth()) {
                Text("Next")
            }
        }
    }
}
