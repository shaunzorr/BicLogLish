package com.bicloglish.app.screenshots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bicloglish.app.ui.backup.BackupScreen
import com.bicloglish.app.ui.editor.EntryEditorScreen
import com.bicloglish.app.ui.fx.StarfieldBackground
import com.bicloglish.app.ui.theme.BicLogLishTheme
import com.bicloglish.app.ui.update.UpdateScreen
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Screens behind menus that the click-through test can't open under Robolectric, rendered directly. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi", application = ScreenshotApp::class)
class FormScreenshots {
    @get:Rule
    val compose = createComposeRule()

    private fun render(name: String, content: @Composable () -> Unit) {
        compose.setContent {
            BicLogLishTheme {
                Box(Modifier.fillMaxSize()) {
                    StarfieldBackground(Modifier.fillMaxSize())
                    content()
                }
            }
        }
        compose.mainClock.advanceTimeBy(800)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Test fun editor() = render("21_editor") { EntryEditorScreen(onDone = {}) }

    @Test fun backup() = render("23_backup") { BackupScreen(onBack = {}) }

    @Test fun updates() = render("24_updates") { UpdateScreen(onBack = {}) }
}
