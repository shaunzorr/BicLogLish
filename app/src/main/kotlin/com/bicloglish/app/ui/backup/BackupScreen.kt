package com.bicloglish.app.ui.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.BorderStroke
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.components.AppCards
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.ui.components.ScreenScaffold
import java.text.DateFormat
import java.util.Date

@Composable
fun BackupScreen(
    onBack: () -> Unit,
    viewModel: BackupViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    var keepSyncing by remember { mutableStateOf(true) }

    val createFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) viewModel.link(uri)
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.restore(uri, keepSyncing)
    }

    ScreenScaffold(title = "Backup & sync", onBack = onBack) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())

            Card(
                colors = AppCards.colors(),
                border = if (status.isLinked) BorderStroke(1.dp, Arcade.Success) else AppCards.border,
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (status.isLinked) {
                        Text("Auto-backup is on", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("File: ${status.fileName}")
                        Text(
                            "Last backup: " + (status.lastBackupMillis?.let {
                                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it))
                            } ?: "never"),
                        )
                        status.lastError?.let {
                            Text("Last error: $it", color = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        Text("Auto-backup is off", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Your saved words, own words and review progress exist only on this phone.")
                    }
                }
            }

            Text("Back up to Google Drive", style = MaterialTheme.typography.titleMedium)
            Text(
                "Tap below, choose Google Drive in the file picker (use the ☰ menu if you don't see it), and save. " +
                    "From then on every change is copied to that file automatically.",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (status.isLinked) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = viewModel::backupNow, enabled = !busy) { Text("Back up now") }
                    OutlinedButton(onClick = viewModel::unlink, enabled = !busy) { Text("Unlink") }
                }
            } else {
                Button(onClick = { createFile.launch("bicloglish-backup.txt") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text("Create backup file on Drive")
                }
            }

            Text("Restore on a new phone", style = MaterialTheme.typography.titleMedium)
            Text(
                "Pick your bicloglish-backup.txt from Google Drive. It is merged with what's on this phone; nothing here is deleted.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = keepSyncing, onCheckedChange = { keepSyncing = it })
                Text("Keep backing up to that file afterwards")
            }
            OutlinedButton(onClick = { openFile.launch(arrayOf("text/plain", "*/*")) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("Restore from backup file")
            }
        }
    }

    message?.let { text ->
        AlertDialog(
            onDismissRequest = viewModel::clearMessage,
            confirmButton = { TextButton(onClick = viewModel::clearMessage) { Text("OK") } },
            text = { Text(text) },
        )
    }
}
