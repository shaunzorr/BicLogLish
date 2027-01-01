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
import com.bicloglish.app.ui.listening.ListeningCard
import com.bicloglish.app.ui.listening.ListeningRound
import com.bicloglish.app.ui.learn.ChoiceStep
import com.bicloglish.app.ui.learn.StudyRounds
import com.bicloglish.app.ui.learn.StudyWordStep
import com.bicloglish.core.learn.Choice
import com.bicloglish.core.learn.FlashcardDirection
import com.bicloglish.core.learn.SentenceBank
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.SittingCard
import com.bicloglish.core.study.StudySitting
import com.bicloglish.core.study.StudyStep
import com.bicloglish.core.listen.ListeningSitting
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.model.UsageExample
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

    @Test fun listeningSentence() = render("26e_listening_sentence") { Listening(picked = null) }

    @Test fun listeningSentenceAnswer() = render("26g_listening_sentence_answer") { Listening(picked = 1) }

    @Composable
    private fun Listening(picked: Int?) {
        val bahay = Entry("x", "house", "", "bahay", gloss = "house, home", cardTagalog = "bahay")
        val sentence = UsageExample(Language.TAGALOG, "Bakit nasa bahay ka?", "Why are you home?")
        val sitting = ListeningSitting.start(listOf(bahay)) { true }.advance(correct = true)
        ListeningCard(
            round = ListeningRound(
                sitting, heard = sentence.text, sentence = sentence, picked = picked,
                choice = Choice(listOf("Where is the market?", sentence.english, "I bought a fish.", "Is it raining now?"), correct = 1),
            ),
            combo = 3, level = null, onTypedChange = {}, onCheck = {}, onGiveUp = {}, onPick = {}, onNext = {}, onNoVoice = {},
        )
    }

    private val markers = listOf("sa" to "to, at, in, on", "ang" to "marks what the sentence is about: \"the\"", "si" to "goes before a name", "mga" to "makes it plural", "ay" to "joins: \"is\"")
        .map { (word, gloss) -> Entry(word, gloss, "", word, gloss = gloss, cardTagalog = word, usage = "m") }
    private val bank = SentenceBank.parse(
        "lang\tword\ttext\tenglish\ntl\tsa\tMay baso sa mesa.\tThere is a glass on the table.\ntl\tsa\tGawin mo sa Lunes.\tDo it Monday.\ntl\tsa\tSa kanan ka lang!\tKeep to the right!",
    )

    @Test fun grammarWordStudy() = render("07j_grammar_study") {
        StudyWordStep(
            session = grammarRound(StudyStep.MEET), entry = markers[0], deck = Deck.TAGALOG, rescue = false, state = null,
            breakdowns = emptyList(), sentences = bank.of(markers[0], Language.TAGALOG), onSkip = {}, hook = null,
            combo = 0, level = null, onSaveHook = {}, onDone = {},
        )
    }

    @Test fun grammarWordChoice() = render("07i_grammar_choice") {
        val round = grammarRound(StudyStep.CHOOSE)
        ChoiceStep(
            session = round, entry = markers[0], deck = Deck.TAGALOG, direction = FlashcardDirection.ENGLISH_TO_TAGALOG,
            choice = round.choice!!, picked = null, combo = 0, level = null, onPick = {}, onContinue = {},
        )
    }

    private fun grammarRound(step: StudyStep) = StudyRounds.prepare(
        StudySitting(listOf(SittingCard(markers[0], step)), emptySet()),
        Language.TAGALOG, Language.TAGALOG, markers, bank,
    )

    @Test fun updates() = render("24_updates") { UpdateScreen(onBack = {}) }
}
