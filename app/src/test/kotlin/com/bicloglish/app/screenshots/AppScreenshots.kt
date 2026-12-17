package com.bicloglish.app.screenshots

import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsNodeInteractionCollection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bicloglish.app.MainActivity
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Drives the real app through every screen and saves a PNG of each to build/screenshots.
 * Not a pass/fail test: it exists so the UI can be reviewed without a phone. Steps that can't be
 * reached are skipped, never fatal.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi", application = ScreenshotApp::class)
class AppScreenshots {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun shot(name: String, settleMs: Long = 700) {
        compose.mainClock.advanceTimeBy(settleMs)
        compose.waitForIdle()
        runCatching { compose.onRoot().captureRoboImage("build/screenshots/$name.png") }
            .onFailure { println("SCREENSHOT FAILED $name: $it") }
    }

    private fun text(t: String, substring: Boolean = false): SemanticsNodeInteractionCollection =
        compose.onAllNodesWithText(t, substring = substring, ignoreCase = true)

    private fun waitFor(t: String, timeout: Long = 20_000): Boolean = try {
        compose.waitUntil(timeout) { text(t, substring = true).fetchSemanticsNodes().isNotEmpty() }
        true
    } catch (e: ComposeTimeoutException) {
        println("NOT FOUND: $t"); false
    }

    /** Scrolls the node into view if it's in a scrollable list, then taps it (or fires its click action). */
    private fun click(t: String, substring: Boolean = false): Boolean = clickNode(text(t, substring).onFirst(), t)

    private fun clickNode(node: SemanticsNodeInteraction, label: String): Boolean = runCatching {
        runCatching { node.performScrollTo() }
        runCatching { node.performClick() }.onFailure { node.performSemanticsAction(SemanticsActions.OnClick) }
        compose.waitForIdle()
    }.onFailure { println("CLICK FAILED $label: $it") }.isSuccess

    private fun back() {
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun step(name: String, block: () -> Unit) {
        runCatching(block).onFailure { println("STEP FAILED $name: $it") }
    }

    @Test
    fun everyScreen() {
        waitFor("PLAY BIKOL", 60_000)
        Seed.apply(dueBikol = 3)
        compose.waitUntil(20_000) { text("2 due", substring = true).fetchSemanticsNodes().isNotEmpty() || text("3 due", substring = true).fetchSemanticsNodes().isNotEmpty() }
        shot("01_play_hub")

        step("review") {
            click("PLAY BIKOL")
            waitFor("START REVIEW")
            shot("02_review_start")
            click("START REVIEW")
            waitFor("CHECK")
            shot("03_review_card")
            // Wrong answer.
            compose.onNode(hasSetTextAction()).performTextInput("zzz")
            click("CHECK")
            shot("04_review_wrong", 1200)
            click("Good")
            shot("05_after_grade", 250)
            // Right answer: whichever seeded card is showing.
            compose.waitForIdle()
            val showing = Seed.bikolDue.firstOrNull { text(it.english).fetchSemanticsNodes().isNotEmpty() }
            if (showing != null) {
                compose.onNode(hasSetTextAction()).performTextInput(showing.bikol.substringBefore('/').substringBefore(',').trim())
                click("CHECK")
                shot("06_review_correct", 1200)
                click("Good")
            } else {
                click("I don't know"); click("Good")
            }
            repeat(4) {
                if (text("CHECK").fetchSemanticsNodes().isNotEmpty()) { click("I don't know"); click("Good") }
            }
            shot("07_results", 3500)
            click("Continue")
            back()
        }

        step("practice") {
            waitFor("Free practice")
            click("Free practice")
            waitFor("START PRACTICE")
            shot("08_practice_setup")
            click("START PRACTICE")
            if (waitFor("SHOW ANSWER", 8_000)) {
                shot("09_practice_card")
                click("SHOW ANSWER")
                shot("10_practice_answer", 1000)
            }
            back(); back()
        }

        step("grammar") {
            waitFor("Grammar")
            click("Grammar")
            shot("11_grammar_list")
            click("1. ", substring = true)
            shot("12_grammar_lesson")
            back(); back()
        }

        step("goals") {
            click("Goals")
            shot("13_goals")
            back()
        }

        step("trophies") {
            click("Trophies")
            shot("14_trophies")
            back()
        }

        step("search") {
            click("Search")
            shot("15_search_empty")
            compose.onNode(hasSetTextAction()).performTextInput("bahay")
            Thread.sleep(1500) // the search debounce runs on a real dispatcher
            shot("16_search_results", 1500)
            clickNode(compose.onAllNodes(hasText("bahay", ignoreCase = true) and hasClickAction() and !hasSetTextAction()).onFirst(), "bahay result")
            shot("17_entry_detail")
            back()
        }

        step("browse") {
            click("Browse")
            shot("18_browse")
            click("entries", substring = true)
            shot("19_category")
            back()
        }

        step("saved") {
            click("Saved")
            shot("20_saved")
            click("Add word")
            shot("21_editor")
            back()
            clickNode(compose.onAllNodesWithContentDescription("More").onFirst(), "More")
            shot("22_saved_menu")
            click("Backup", substring = true)
            shot("23_backup")
            back()
            clickNode(compose.onAllNodesWithContentDescription("More").onFirst(), "More")
            click("update", substring = true)
            shot("24_updates")
        }
    }
}
