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
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.onNodeWithTag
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

    /** A wrong answer overruled as fair, the quickest way past a card. */
    private fun missButGradeGood() {
        compose.onNode(hasSetTextAction()).performTextInput("zzz")
        click("Check")
        waitFor("Good") // marked on a background thread
        click("Good")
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
                missButGradeGood()
            }
            repeat(4) {
                if (text("CHECK").fetchSemanticsNodes().isNotEmpty()) { missButGradeGood() }
            }
            shot("07_results", 3500)
            click("Continue")
            back()
        }

        step("tagalog ladder") {
            waitFor("PLAY TAGALOG")
            click("PLAY TAGALOG")
            waitFor("START REVIEW")
            click("START REVIEW")
            val seen = mutableSetOf<String>()
            fun once(name: String) { if (seen.add(name)) shot(name, 900) }
            fun has(t: String) = text(t, substring = true).fetchSemanticsNodes().isNotEmpty()
            var steps = 0
            var misses = 0
            // Answers are saved on real threads, so waiting is by the clock, not by loop count.
            val end = System.currentTimeMillis() + 120_000
            var lastMove = System.currentTimeMillis()
            while (System.currentTimeMillis() < end && !has("Review complete")) {
                if (System.currentTimeMillis() - lastMove > 10_000) { println("STEP FAILED tagalog ladder: STALLED"); break }
                when {
                    // A level-up in the middle of the review.
                    has("Tap to continue") -> click("Tap to continue")
                    has("Got it: test me") -> {
                        once(if (has("keep missing")) "07b_rescue" else "07c_meet")
                        click("Got it: test me")
                    }
                    has("Pick the") -> {
                        once(if (has("WHICH ONE FITS")) "07i_grammar_choice" else "07d_choice")
                        clickNode(compose.onNodeWithTag("choice-0"), "choice")
                        shot("tmp", 900)
                        if (has("Next")) { once("07e_choice_wrong"); click("Next") }
                    }
                    has("Fill in the") -> {
                        once("07f_context")
                        compose.onNode(hasSetTextAction()).performTextInput("zzz")
                        click("Check")
                        waitFor("Good")
                        once("07g_context_answer")
                        // Missing some brings grammar words back as "which one fits?".
                        click(if (misses++ < 14) "Again" else "Good")
                    }
                    // Miss everything once: the word you keep missing then gets its rescue card.
                    has("Check") && misses++ < 14 -> {
                        click("Hint")
                        once("07a_hint")
                        click("I don't know")
                        once("07a_gave_up")
                        click("Again")
                    }
                    has("Check") -> missButGradeGood()
                    else -> {
                        Thread.sleep(20)
                        compose.mainClock.advanceTimeBy(100)
                        compose.waitForIdle()
                        continue
                    }
                }
                steps++
                lastMove = System.currentTimeMillis()
            }
            println("STEP tagalog ladder finished=${has("Review complete")} after $steps exercises")
            shot("07h_tagalog_results", 3500)
            click("Continue")
            back()
        }

        step("my words") {
            waitFor("My words")
            click("My words")
            waitFor("Skip")
            shot("25_words_coming")
            click("Skip")
            click("Dropped", substring = true)
            waitFor("Bring back")
            shot("25b_words_dropped")
            back()
        }

        step("listening") {
            waitFor("Listening")
            click("Listening")
            waitFor("Start listening")
            shot("26_listening_start")
            click("Start listening")
            waitFor("Type the English")
            shot("26b_listening_word")
            val seen = mutableSetOf<String>()
            fun once(name: String) { if (seen.add(name)) shot(name, 700) }
            fun has(t: String) = text(t, substring = true).fetchSemanticsNodes().isNotEmpty()
            val end = System.currentTimeMillis() + 60_000
            var steps = 0
            while (System.currentTimeMillis() < end && !has("complete")) {
                when {
                    has("Tap to continue") -> click("Tap to continue")
                    text("Next").fetchSemanticsNodes().isNotEmpty() -> {
                        once(if (has("WHAT WAS SAID")) "26d_listening_sentence_answer" else "26c_listening_answer")
                        click("Next")
                    }
                    has("WHAT WAS SAID") || has("LISTEN AGAIN") -> {
                        once(if (has("WHAT WAS SAID")) "26e_listening_sentence" else "26f_listening_pick")
                        clickNode(compose.onNodeWithTag("listen-0"), "listen")
                    }
                    has("Type the English") -> click("I don't know")
                    else -> { Thread.sleep(20); compose.mainClock.advanceTimeBy(100); compose.waitForIdle(); continue }
                }
                steps++
                // Recognise words from the second time round so the round can end.
                if (steps > 40) break
            }
            println("STEP listening reached ${seen.size} views in $steps steps")
            back(); back()
        }

        step("problem words") {
            waitFor("Problem words")
            click("Problem words")
            shot("13b_problem_words")
            back()
        }

        step("confused pairs") {
            waitFor("Confused pairs")
            click("Confused pairs")
            waitFor("Drill")
            shot("13c_confused_pairs")
            click("Drill")
            shot("13d_pair_contrast")
            click("I see the difference: test me")
            shot("13e_pair_question")
            var n = 0
            while (n++ < 20 && text("Back to pairs").fetchSemanticsNodes().isEmpty()) {
                if (text("Next").fetchSemanticsNodes().isNotEmpty()) click("Next")
                else clickNode(compose.onNodeWithTag("option-0"), "option")
                compose.mainClock.advanceTimeBy(800)
                compose.waitForIdle()
            }
            shot("13f_pair_result")
            click("Back to pairs")
            back()
        }

        step("practice") {
            waitFor("Free practice")
            click("Free practice")
            waitFor("START PRACTICE")
            shot("08_practice_setup")
            click("START PRACTICE")
            // Troubling words come first (hardest first) and start with pick-from-four.
            var n = 0
            while (n++ < 80 && text("I don't know").fetchSemanticsNodes().isEmpty()) {
                when {
                    text("Pick the", substring = true).fetchSemanticsNodes().isNotEmpty() -> {
                        shot("09b_practice_choice")
                        clickNode(compose.onNodeWithTag("choice-0"), "choice")
                        compose.mainClock.advanceTimeBy(900)
                        if (text("Next").fetchSemanticsNodes().isNotEmpty()) click("Next")
                    }
                    text("Got it: test me").fetchSemanticsNodes().isNotEmpty() -> click("Got it: test me")
                    else -> compose.mainClock.advanceTimeBy(500)
                }
                compose.waitForIdle()
            }
            if (waitFor("I don't know", 8_000)) {
                shot("09_practice_card")
                compose.onNode(hasSetTextAction()).performTextInput("zzz")
                click("Check")
                shot("10_practice_answer", 1200)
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
            click("🏆")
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
            // A word with a root + affix breakdown.
            compose.onNode(hasSetTextAction()).performTextClearance()
            compose.onNode(hasSetTextAction()).performTextInput("kumain")
            Thread.sleep(1500)
            compose.mainClock.advanceTimeBy(1500)
            clickNode(compose.onAllNodes(hasText("kumain", ignoreCase = true) and hasClickAction() and !hasSetTextAction()).onFirst(), "kumain result")
            shot("17b_entry_breakdown")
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
            // Editor, backup and updates are rendered by FormScreenshots: the FAB and overflow menu
            // don't respond to synthetic taps under Robolectric.
        }
    }
}
