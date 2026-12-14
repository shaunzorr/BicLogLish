package com.bicloglish.app.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.update.UpdateState

/** App-wide prompt: checks on launch and pops up when a newer build is out. */
@Composable
fun UpdatePrompt(viewModel: UpdateViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    LaunchedEffect(Unit) { viewModel.checkIfDue() }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snoozed by viewModel.snoozedVersion.collectAsStateWithLifecycle()
    val update = state.update ?: return
    if (update.versionCode == snoozed) return

    AlertDialog(
        onDismissRequest = { viewModel.later(update) },
        title = { Text("Update available: ${update.versionName}") },
        text = { UpdateDetails(state, currentVersion = viewModel.currentVersion) },
        confirmButton = { UpdatePrimaryAction(state, viewModel) },
        dismissButton = { TextButton(onClick = { viewModel.later(update) }) { Text("Later") } },
    )
}

@Composable
fun UpdateDetails(state: UpdateState, currentVersion: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("You have $currentVersion.", style = MaterialTheme.typography.bodyMedium)
        val notes = state.update?.notes.orEmpty()
        if (notes.isNotBlank()) {
            Text(
                notes,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState()),
            )
        }
        when (state) {
            is UpdateState.Downloading -> {
                LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                Text("Downloading… ${(state.progress * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
            }
            is UpdateState.ReadyToInstall -> Text(
                "Downloaded. If Android asks, allow BicLogLish to install apps, then come back and tap Install.",
                style = MaterialTheme.typography.bodySmall,
            )
            is UpdateState.Failed -> Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            else -> Unit
        }
    }
}

@Composable
fun UpdatePrimaryAction(state: UpdateState, viewModel: UpdateViewModel) {
    when (state) {
        is UpdateState.Available -> Button(onClick = { viewModel.download(state.update) }) { Text("Update") }
        is UpdateState.Downloading -> Button(onClick = {}, enabled = false) { Text("Downloading") }
        is UpdateState.ReadyToInstall -> Button(onClick = { viewModel.install(state) }) { Text("Install") }
        is UpdateState.Failed -> state.update?.let { u -> Button(onClick = { viewModel.download(u) }) { Text("Retry") } }
        else -> Unit
    }
}
