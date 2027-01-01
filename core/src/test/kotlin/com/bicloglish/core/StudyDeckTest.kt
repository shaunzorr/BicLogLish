package com.bicloglish.core

import com.bicloglish.core.backup.BackupCodec
import com.bicloglish.core.backup.BackupData
import com.bicloglish.core.io.TsvDictionaryCodec
import com.bicloglish.core.learn.AnswerChecker
import com.bicloglish.core.learn.AnswerVerdict
import com.bicloglish.core.learn.ChoiceBuilder
import com.bicloglish.core.learn.ClozeBuilder
import com.bicloglish.core.learn.SentenceBank
import com.bicloglish.core.listen.ListenStep
import com.bicloglish.core.listen.ListeningSitting
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.model.PartOfSpeech
import com.bicloglish.core.morphology.WordBreakdowns
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.StudyChoices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** Guards the shipped study decks: what the cards teach and how they say it. */
class StudyDeckTest {
    private val assets = File("../app/src/main/assets")
    private val entries = TsvDictionaryCodec.decode(File(assets, "dictionary.tsv").readText())
    private val bank = SentenceBank.parse(File(assets, "sentences.tsv").readText())
    private val tagalog = entries.filter { it.tagalogCoreRank != null }
    private val bikol = entries.filter { it.coreRank != null }

    private fun word(tl: String) = tagalog.first { it.card(Language.TAGALOG) == tl }

    @Test
    fun `no numbers, and every card meaning is short and its own`() {
        assertTrue((tagalog + bikol).none { it.partOfSpeech == PartOfSpeech.NUMBER && it.gloss != "first" })
        val long = (tagalog + bikol).filter { it.card(Language.ENGLISH).length > 46 }.map { it.card(Language.ENGLISH) }
        assertEquals(emptyList<String>(), long)
        val repeated = tagalog.groupBy { it.gloss }.filter { it.value.size > 1 }.keys
        assertEquals(emptySet<String>(), repeated)
        assertTrue(tagalog.all { it.gloss.isNotBlank() && it.cardTagalog.isNotBlank() })
    }

    @Test
    fun `everyday words have their everyday meaning`() {
        mapOf("baso" to "drinking glass", "batas" to "law", "daga" to "mouse, rat", "pari" to "priest", "hininga" to "breath", "sala" to "living room")
            .forEach { (tl, meaning) -> assertEquals(meaning, word(tl).card(Language.ENGLISH)) }
        // The old wrong row is out, and a card shows one word, not "atip / bubong".
        assertTrue(entries.filter { it.tagalog == "baso" && "spleen" in it.english }.all { "tl" in it.skippedIn })
        assertEquals("bubong", word("bubong").card(Language.TAGALOG))
    }

    @Test
    fun `grammar words are always asked inside one of several sentences`() {
        val grammar = tagalog.filter { it.isGrammarWord(Language.TAGALOG) }
        assertTrue(grammar.size >= 20)
        grammar.forEach { w ->
            val clozes = ClozeBuilder.all(w, Language.TAGALOG, bank)
            assertTrue("${w.cardTagalog}: ${clozes.size}", clozes.size >= 3)
        }
        bikol.filter { it.isGrammarWord(Language.BIKOL) }.forEach { assertTrue(it.bikol, ClozeBuilder.all(it, Language.BIKOL, bank).isNotEmpty()) }
        val choice = ChoiceBuilder.build(word("sa"), tagalog, Language.TAGALOG, Random(1))
        assertEquals("sa", choice.options[choice.correct])
        assertEquals(4, choice.options.size)
        val markers = grammar.filter { it.usage(Language.TAGALOG) == "m" }.map { it.card(Language.TAGALOG) }.toSet()
        assertTrue(choice.options.all { it in markers })
    }

    @Test
    fun `a card's breakdown is of the card's word`() {
        val breakdowns = WordBreakdowns(entries)
        assertTrue(breakdowns.of(word("halika"), Language.TAGALOG).isEmpty())
        assertEquals("kain", breakdowns.of(word("kumain"), Language.TAGALOG).single().breakdown.root)
    }

    @Test
    fun `your choice beats the deck's`() {
        val dropped = Entry("x", "spleen", "", "baso", skippedIn = setOf("tl"))
        assertFalse(StudyChoices.EMPTY.studies(Deck.TAGALOG, dropped))
        assertTrue(StudyChoices.EMPTY.studies(Deck.BIKOL, dropped))
        val choices = StudyChoices.EMPTY.with(Deck.TAGALOG, "x", true).with(Deck.BIKOL, "x", false)
        assertTrue(choices.studies(Deck.TAGALOG, dropped))
        assertFalse(choices.studies(Deck.BIKOL, dropped))
        val data = BackupData(emptySet(), emptyList(), emptyMap(), choices = choices)
        assertEquals(choices, BackupCodec.decode(BackupCodec.encode(data)).choices)
    }

    @Test
    fun `listening goes word, then sentence, and a miss is helped`() {
        val words = (1..6).map { Entry("w$it", "m$it", "", "salita$it") }
        var s = ListeningSitting.start(words) { it.id != "w2" }
        s = s.advance(false)
        assertEquals("w1" to ListenStep.PICK, s.queue[1].let { it.entry.id to it.step })
        s = s.advance(true) // w2 has no sentence: done once recognised
        assertEquals(setOf("w2"), s.done)
        val random = Random(2)
        var steps = 0
        while (!s.isFinished) {
            assertTrue(steps++ < 500)
            s = s.advance(random.nextInt(3) > 0)
        }
        assertEquals(6, s.done.size)
        assertNotNull(bank)
    }
}
