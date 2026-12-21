package com.bicloglish.app.ui.crash

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bicloglish.app.crash.CrashLog
import com.bicloglish.app.ui.theme.Arcade

/** On launch after a crash: shows the saved report with Share and Copy, so it can be sent for a fix. */
@Composable
fun CrashReportPrompt(crashLog: CrashLog) {
    val context = LocalContext.current
    var report by remember { mutableStateOf(crashLog.pending()) }
    val text = report ?: return
    fun dismiss() {
        crashLog.clear()
        report = null
    }
    AlertDialog(
        onDismissRequest = ::dismiss,
        title = { Text("Something went wrong last time") },
        text = {
            Column {
                Text(
                    "BicLogLish hit an error. Share this report so it can be fixed. It contains only the error, " +
                        "the app version and your phone model.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = Arcade.TextDim,
                    modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, "BicLogLish crash report")
                    .putExtra(Intent.EXTRA_TEXT, text)
                runCatching { context.startActivity(Intent.createChooser(send, "Share crash report")) }
                dismiss()
            }) { Text("Share") }
        },
        dismissButton = {
            TextButton(onClick = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("BicLogLish crash report", text))
                dismiss()
            }) { Text("Copy") }
        },
    )
}
