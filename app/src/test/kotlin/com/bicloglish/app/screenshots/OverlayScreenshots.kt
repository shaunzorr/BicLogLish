package com.bicloglish.app.screenshots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bicloglish.app.game.Cue
import com.bicloglish.app.ui.fx.FxController
import com.bicloglish.app.ui.fx.FxHost
import com.bicloglish.app.ui.fx.StarfieldBackground
import com.bicloglish.app.ui.game.BigMoment
import com.bicloglish.app.ui.game.CelebrationController
import com.bicloglish.app.ui.game.CelebrationOverlays
import com.bicloglish.app.ui.game.SessionResults
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.theme.BicLogLishTheme
import com.bicloglish.core.game.ChestReward
import com.bicloglish.core.game.Levels
import com.bicloglish.core.game.Rarity
import com.bicloglish.core.game.SessionRun
import com.bicloglish.core.study.Deck
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The celebration screens, frozen mid-animation, for design review. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi", application = ScreenshotApp::class)
class OverlayScreenshots {
    @get:Rule
    val compose = createComposeRule()

    private fun render(name: String, atMs: Long, setup: (CelebrationController) -> Unit, chests: Int = 2) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val controller = remember { CelebrationController().also(setup) }
            Frame {
                CelebrationOverlays(controller, chests) { ChestReward.Xp(350, Rarity.EPIC) }
            }
        }
        compose.mainClock.advanceTimeBy(atMs)
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Composable
    private fun Frame(content: @Composable () -> Unit) {
        BicLogLishTheme {
            Box(Modifier.fillMaxSize()) {
                StarfieldBackground(Modifier.fillMaxSize())
                FxHost(remember { FxController(null) }, overlays = content) {}
            }
        }
    }

    @Test fun levelUp() = render("30_level_up", 1800, { it.big += BigMoment.LevelUp(10, Levels.rankFor(10), true) })

    @Test fun goal() = render("31_goal", 1200, { it.big += BigMoment.Goal(Deck.TAGALOG, 7) })

    @Test fun toast() = render("32_toast", 900, {
        it.toast("🔥", "Achievement · Rare", "Unstoppable", "Hit a 25 combo · +75 XP", Arcade.rarity(Rarity.RARE), Cue.ACHIEVEMENT, Rarity.RARE)
    })

    @Test fun chestClosed() = render("33_chest", 600, { it.openChest() })

    @Test fun chestOpen() {
        render("34_chest_tapping", 600, { it.openChest() })
        repeat(3) {
            compose.onRoot().performClick()
            compose.mainClock.advanceTimeBy(500)
        }
        compose.mainClock.advanceTimeBy(1500)
        compose.onRoot().captureRoboImage("build/screenshots/35_chest_open.png")
    }

    @Test fun results() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            Frame {
                SessionResults(
                    run = SessionRun(Deck.BIKOL, combo = 4, bestCombo = 12, answers = 14, correct = 14, misses = 0, newWords = 5, xp = 412),
                    progress = Levels.progress(2350),
                    onContinue = {},
                )
            }
        }
        compose.mainClock.advanceTimeBy(4000)
        compose.onRoot().captureRoboImage("build/screenshots/36_results_perfect.png")
    }
}
