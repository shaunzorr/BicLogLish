package com.bicloglish.app.ui.listening

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.audio.Speaker
import com.bicloglish.app.game.Cue
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.ui.components.LocalSpeaker
import com.bicloglish.app.ui.components.ScreenScaffold
import com.bicloglish.app.ui.fx.BurstPreset
import com.bicloglish.app.ui.fx.GameButton
import com.bicloglish.app.ui.fx.LocalFx
import com.bicloglish.app.ui.game.ArcadePanel
import com.bicloglish.app.ui.game.GlowProgress
import com.bicloglish.app.ui.game.SessionHud
import com.bicloglish.app.ui.game.SessionResults
import com.bicloglish.app.ui.learn.TypedAnswerInput
import com.bicloglish.app.ui.learn.VerdictBanner
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.theme.WordStyle
import com.bicloglish.app.ui.theme.displayStyle
import com.bicloglish.app.ui.theme.labelCaps
import com.bicloglish.core.game.LevelProgress
import com.bicloglish.core.listen.ListenStep
import com.bicloglish.core.model.Language

@Composable
fun ListeningScreen(
    onBack: () -> Unit,
    viewModel: ListeningViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ready by viewModel.readyCount.collectAsStateWithLifecycle()
    val run by viewModel.run.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val round = state.round
    val results = state.results

    ScreenScaffold(
        title = "Tagalog listening",
        onBack = { if (round != null) viewModel.end() else onBack() },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                round == null -> ListeningStart(ready, state.noVoice, onStart = viewModel::start)
                state.noVoice -> NoVoice(onRetry = viewModel::onVoiceRetry)
                results != null -> SessionResults(run = results, progress = profile?.level, onContinue = viewModel::end)
                round.sitting.isFinished -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                else -> ListeningCard(
                    round = round,
                    combo = run?.combo ?: 0,
                    level = profile?.level,
                    onTypedChange = viewModel::onTypedChange,
                    onCheck = viewModel::check,
                    onGiveUp = viewModel::giveUp,
                    onPick = viewModel::pick,
                    onNext = viewModel::next,
                    onNoVoice = viewModel::onNoVoice,
                )
            }
        }
    }
}

@Composable
private fun ListeningStart(ready: Int, noVoice: Boolean, onStart: () -> Unit) {
    val enough = ready >= ListeningViewModel.MIN_WORDS
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ArcadePanel(accent = Arcade.Teal) {
            Text("CATCH IT BY EAR", style = labelCaps(13), color = Arcade.Teal)
            Text(
                "Hear a word you've learned and type what it means, then pick it out of a whole sentence. " +
                    "The Tagalog stays hidden until you've answered.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                if (enough) "$ready words ready" else "Learn ${ListeningViewModel.MIN_WORDS - ready} more Tagalog words in reviews first.",
                style = MaterialTheme.typography.titleMedium,
                color = if (enough) Arcade.Text else Arcade.Orange,
            )
        }
        GameButton(onClick = onStart, color = Arcade.Teal, enabled = enough, height = 64.dp, modifier = Modifier.fillMaxWidth()) {
            Text("Start listening", style = displayStyle(22))
        }
        Text(
            "Counts toward your Tagalog goal and streak. It never changes your review schedule. " +
                "The voice is your phone's own; there's no Bikol voice, so this is Tagalog only.",
            style = MaterialTheme.typography.bodySmall,
            color = Arcade.TextDim,
        )
        if (noVoice) NoVoice(onRetry = null)
    }
}

@Composable
private fun NoVoice(onRetry: (() -> Unit)?) {
    val speaker = LocalSpeaker.current
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ArcadePanel(accent = Arcade.Danger) {
            Text("No Tagalog voice on this phone", style = MaterialTheme.typography.titleMedium)
            Text(
                "Install \"Filipino (Philippines)\" in Settings → Text-to-speech output → Google speech → Install voice data, then close and reopen the app.",
                style = MaterialTheme.typography.bodyMedium,
                color = Arcade.TextDim,
            )
        }
        GameButton(onClick = { speaker?.openVoiceInstall() }, color = Arcade.Primary, modifier = Modifier.fillMaxWidth()) { Text("Open voice settings") }
        if (onRetry != null) {
            GameButton(onClick = onRetry, color = Arcade.SurfaceHigh, modifier = Modifier.fillMaxWidth()) { Text("Try again") }
        }
    }
}

@Composable
internal fun ListeningCard(
    round: ListeningRound,
    combo: Int,
    level: LevelProgress?,
    onTypedChange: (String) -> Unit,
    onCheck: () -> Unit,
    onGiveUp: () -> Unit,
    onPick: (Int) -> Unit,
    onNext: () -> Unit,
    onNoVoice: () -> Unit,
) {
    val entry = round.entry ?: return
    val fx = LocalFx.current
    val speaker = LocalSpeaker.current
    val play = { rate: Float ->
        if (speaker == null) onNoVoice() else speaker.speak(round.heard, Language.TAGALOG, rate, onNoVoice)
    }
    LaunchedEffect(round.sitting.answered) { play(Speaker.SPEECH_RATE) }
    LaunchedEffect(round.isAnswered) {
        if (!round.isAnswered) return@LaunchedEffect
        if (round.isCorrect) {
            fx.feedback?.play(Cue.TYPED_CORRECT)
            fx.burst(BurstPreset.CORRECT, palette = Arcade.successPalette)
        } else {
            fx.feedback?.play(Cue.WRONG)
            fx.shake(0.2f)
        }
    }
    Column(Modifier.fillMaxSize().imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SessionHud(combo, level)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlowProgress(round.sitting.done.size.toFloat() / round.sitting.total.coerceAtLeast(1), Arcade.Teal, Modifier.weight(1f))
            Text("${round.sitting.total - round.sitting.done.size} left", style = MaterialTheme.typography.labelLarge, color = Arcade.TextDim)
        }
        ArcadePanel(accent = if (!round.isAnswered) Arcade.Teal else if (round.isCorrect) Arcade.Success else Arcade.Danger, modifier = Modifier.weight(1f)) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            ) {
                Text(
                    when (round.step) {
                        ListenStep.SENTENCE -> "WHAT WAS SAID?"
                        ListenStep.PICK -> "LISTEN AGAIN"
                        else -> "WHAT DOES IT MEAN?"
                    },
                    style = labelCaps(13),
                    color = Arcade.Teal,
                )
                if (round.isAnswered) {
                    round.check?.let { VerdictBanner(it) }
                    Text(
                        round.heard,
                        style = if (round.sentence == null) WordStyle else MaterialTheme.typography.headlineSmall,
                        color = Arcade.Text,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        round.sentence?.english ?: entry.card(Language.ENGLISH),
                        style = MaterialTheme.typography.titleMedium,
                        color = Arcade.TextDim,
                        textAlign = TextAlign.Center,
                    )
                    if (round.sentence != null) {
                        Text(
                            "${entry.card(Language.TAGALOG)} = ${entry.card(Language.ENGLISH)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Arcade.Teal,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GameButton(onClick = { play(Speaker.SPEECH_RATE) }, color = Arcade.Teal, cue = null, modifier = Modifier.weight(1f)) { Text("🔊 Again") }
                    GameButton(onClick = { play(Speaker.SLOW_RATE) }, color = Arcade.SurfaceHigh, cue = null, modifier = Modifier.weight(1f)) { Text("🐢 Slow") }
                }
            }
        }
        val choice = round.choice
        if (choice != null) {
            choice.options.forEachIndexed { i, option ->
                val right = i == choice.correct
                GameButton(
                    onClick = { onPick(i) },
                    color = when {
                        !round.isAnswered -> Arcade.SurfaceHigh
                        right -> Arcade.Success
                        i == round.picked -> Arcade.Danger
                        else -> Arcade.Surface
                    },
                    contentColor = if (!round.isAnswered || (!right && i != round.picked)) Arcade.Text else null,
                    enabled = !round.isAnswered || right || i == round.picked,
                    cue = null,
                    modifier = Modifier.fillMaxWidth().testTag("listen-$i"),
                ) {
                    Text(option, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center)
                }
            }
        } else if (!round.isAnswered) {
            TypedAnswerInput(
                key = "${entry.id}-${round.sitting.answered}",
                text = round.typed,
                answerLanguage = "English",
                onTextChange = onTypedChange,
                onCheck = onCheck,
                onGiveUp = onGiveUp,
            )
        }
        if (round.isAnswered) {
            GameButton(onClick = onNext, color = Arcade.Primary, modifier = Modifier.fillMaxWidth()) { Text("Next") }
        }
    }
}
