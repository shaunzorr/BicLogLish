package com.bicloglish.app.ui.update

import android.content.Intent
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import com.bicloglish.app.ui.about.LicensesSection
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.ui.components.ScreenScaffold
import com.bicloglish.app.update.UpdateState
import java.text.DateFormat
import java.util.Date

@Composable
fun UpdateScreen(
    onBack: () -> Unit,
    viewModel: UpdateViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    ScreenScaffold(title = "App updates", onBack = onBack) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("BicLogLish ${viewModel.currentVersion}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(
                "The app checks for new builds when you open it (at most every few hours). " +
                    "Updating keeps all your words, progress and settings.",
                style = MaterialTheme.typography.bodyMedium,
            )
            when (val s = state) {
                UpdateState.Idle -> Unit
                UpdateState.Checking -> CircularProgressIndicator()
                is UpdateState.UpToDate -> Text(
                    "You're on the latest version. Checked ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(s.checkedAt))}.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                is UpdateState.Failed -> if (s.update == null) {
                    Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
                else -> Unit
            }
            state.update?.let { update ->
                Text("Version ${update.versionName} is available", style = MaterialTheme.typography.titleMedium)
                UpdateDetails(state, viewModel.currentVersion)
                UpdatePrimaryAction(state, viewModel)
                OutlinedButton(onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.pageUrl)))
                }) { Text("Open release page") }
            }
            if (state !is UpdateState.Checking && state !is UpdateState.Downloading) {
                OutlinedButton(onClick = viewModel::checkNow) { Text("Check now") }
            }
            Spacer(Modifier.height(12.dp))
            LicensesSection()
        }
    }
}
