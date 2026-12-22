package com.bicloglish.app.ui.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.bicloglish.app.ui.theme.Arcade

/** A third-party component the app bundles, and the licence file shipped for it in assets/licenses. */
private data class Notice(val name: String, val detail: String, val file: String)

private val notices = listOf(
    Notice("Lilita One", "Font by Juan Montoreano · SIL Open Font License 1.1", "licenses/LilitaOne-OFL.txt"),
    Notice("Fredoka", "Font by the Fredoka Project Authors · SIL Open Font License 1.1", "licenses/Fredoka-OFL.txt"),
)

/** "Open-source licences" list; tapping an item shows its full licence text. */
@Composable
fun LicensesSection() {
    val context = LocalContext.current
    var open by remember { mutableStateOf<Notice?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Open-source licences", style = MaterialTheme.typography.titleMedium)
        Text(
            "Dictionary data includes Wiktionary content (CC BY-SA 4.0), credited on each entry. " +
                "Many Tagalog example sentences come from Tatoeba (tatoeba.org, CC BY 2.0 FR).",
            style = MaterialTheme.typography.bodySmall,
            color = Arcade.TextDim,
        )
        notices.forEach { notice ->
            TextButton(onClick = { open = notice }) {
                Column {
                    Text(notice.name, style = MaterialTheme.typography.labelLarge)
                    Text(notice.detail, style = MaterialTheme.typography.bodySmall, color = Arcade.TextDim)
                }
            }
        }
    }
    open?.let { notice ->
        val text = remember(notice) {
            runCatching { context.assets.open(notice.file).bufferedReader().use { it.readText() } }.getOrDefault("Licence file missing.")
        }
        AlertDialog(
            onDismissRequest = { open = null },
            confirmButton = { TextButton(onClick = { open = null }) { Text("Close") } },
            title = { Text(notice.name) },
            text = {
                Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.verticalScroll(rememberScrollState()))
            },
        )
    }
}
