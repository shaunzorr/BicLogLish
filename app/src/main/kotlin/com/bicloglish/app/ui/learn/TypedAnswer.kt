package com.bicloglish.app.ui.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bicloglish.app.game.Cue
import com.bicloglish.app.ui.fx.BurstPreset
import com.bicloglish.app.ui.fx.GameButton
import com.bicloglish.app.ui.fx.LocalFx
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.theme.displayStyle
import com.bicloglish.core.learn.AnswerCheck
import com.bicloglish.core.learn.AnswerVerdict
import com.bicloglish.core.learn.Cloze

// Typed-answer pieces shared by review and free practice.

/** The moment a typed answer is checked: a chime and sparks, or a buzz, burst and shake ([onMiss]). */
@Composable
internal fun VerdictEffects(check: AnswerCheck?, onMiss: () -> Unit) {
    val fx = LocalFx.current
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
                onMiss()
            }
            null -> Unit
        }
    }
}

@Composable
internal fun TypedAnswerInput(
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
internal fun VerdictBanner(check: AnswerCheck) {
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

/** After a wrong typed answer that was another real word: what that word means, so the two get told apart. */
@Composable
internal fun ConfusionNote(other: com.bicloglish.core.model.Entry, language: com.bicloglish.core.model.Language) {
    Column(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "\"${other.card(language)}\" is a different word: ${other.card(com.bicloglish.core.model.Language.ENGLISH)}",
            style = MaterialTheme.typography.bodyMedium,
            color = Arcade.Orange,
            textAlign = TextAlign.Center,
        )
        Text("Added to Confused pairs to drill side by side.", style = MaterialTheme.typography.bodySmall, color = Arcade.TextDim, textAlign = TextAlign.Center)
    }
}

/** A nudge before giving up: your hook if there is one, then the first letter and length. */
@Composable
internal fun RecallHint(hinted: Boolean, hint: String, hook: String?, onHint: () -> Unit) {
    if (hinted) {
        hook?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Arcade.Text, textAlign = TextAlign.Center) }
        Text(hint, style = MaterialTheme.typography.titleLarge, color = Arcade.Primary, textAlign = TextAlign.Center)
    } else {
        TextButton(onClick = onHint) { Text("Hint") }
    }
}

/** The whole sentence once answered, with the word you were asked for picked out. */
@Composable
internal fun CompletedSentence(cloze: Cloze, color: Color) {
    Text(
        buildAnnotatedString {
            append(cloze.before)
            withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) { append(cloze.answer) }
            append(cloze.after)
        },
        style = MaterialTheme.typography.titleMedium,
        color = Arcade.Text,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 8.dp),
    )
}
