package com.bicloglish.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import com.bicloglish.app.ui.components.LocalSpeaker
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import com.bicloglish.app.reminders.ReminderNotifier
import com.bicloglish.app.ui.navigation.BicLogLishRoot
import com.bicloglish.app.ui.theme.BicLogLishTheme
import com.bicloglish.app.ui.game.GameFxRoot
import com.bicloglish.app.ui.crash.CrashReportPrompt

class MainActivity : ComponentActivity() {
    /** Incremented each time a reminder notification is tapped, so the UI can jump to Learn. */
    private val openLearnRequests = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handle(intent)
        setContent {
            val container = (application as BicLogLishApp).container
            BicLogLishTheme {
                CompositionLocalProvider(LocalSpeaker provides container.speaker) {
                    GameFxRoot(container.gameRepository, container.feedback) {
                        BicLogLishRoot(openLearnRequest = openLearnRequests.intValue)
                        CrashReportPrompt(container.crashLog)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        if (intent?.getBooleanExtra(ReminderNotifier.EXTRA_OPEN_LEARN, false) == true) {
            intent.removeExtra(ReminderNotifier.EXTRA_OPEN_LEARN)
            openLearnRequests.intValue++
        }
    }
}
