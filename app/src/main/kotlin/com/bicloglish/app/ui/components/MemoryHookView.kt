package com.bicloglish.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.theme.labelCaps

/** How to write a good hook: the keyword method, the best-tested mnemonic for new vocabulary. */
const val MEMORY_HOOK_TIP =
    "Link the sound of the word to an English word, then picture the two together, the sillier the better. " +
        "bili sounds like \"Billy\": picture Billy buying everything in the shop."

/**
 * Shows your memory hook for a word and lets you write or change it. [emphasised] is for words you keep
 * missing: the box opens straight away with the tip.
 */
@Composable
fun MemoryHookEditor(
    hook: String?,
    word: String,
    onSave: (String) -> Unit,
    modifier: Modifier = Modifier,
    emphasised: Boolean = false,
    label: String = "MEMORY HOOK",
) {
    var editing by rememberSaveable(word) { mutableStateOf(emphasised && hook.isNullOrBlank()) }
    var draft by rememberSaveable(word) { mutableStateOf(hook.orEmpty()) }
    // Moving on with an unsaved hook keeps it: what you just wrote is the whole point of the card.
    val leave by rememberUpdatedState {
        if (editing && draft.isNotBlank() && draft != hook) onSave(draft)
    }
    DisposableEffect(Unit) { onDispose { leave() } }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label.uppercase(), style = labelCaps(12), color = Arcade.TextDim)
        if (editing) {
            Text(MEMORY_HOOK_TIP, style = MaterialTheme.typography.bodySmall, color = Arcade.TextDim)
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("$word sounds like…") },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Arcade.Primary,
                    unfocusedBorderColor = Arcade.Outline,
                    focusedContainerColor = Arcade.Surface,
                    unfocusedContainerColor = Arcade.Surface,
                ),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onSave(draft); editing = false }) { Text("Save hook") }
                TextButton(onClick = { draft = hook.orEmpty(); editing = false }) { Text("Cancel", color = Arcade.TextDim) }
            }
        } else if (!hook.isNullOrBlank()) {
            Text(hook, style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic, color = Arcade.Text)
            TextButton(onClick = { draft = hook; editing = true }) { Text("Change hook") }
        } else {
            TextButton(onClick = { editing = true }) { Text("Write a memory hook for $word") }
        }
    }
}

/** Your hook in one line, for the back of a study card. */
@Composable
fun MemoryHookLine(hook: String?, modifier: Modifier = Modifier) {
    if (hook.isNullOrBlank()) return
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("YOUR HOOK", style = labelCaps(11), color = Arcade.TextDim)
        Text(hook, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic, color = Arcade.Text, textAlign = TextAlign.Center)
    }
}
