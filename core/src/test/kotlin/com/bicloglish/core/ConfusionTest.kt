package com.bicloglish.core

import com.bicloglish.core.backup.BackupCodec
import com.bicloglish.core.backup.BackupData
import com.bicloglish.core.confusion.AnswerIndex
import com.bicloglish.core.confusion.ConfusedPair
import com.bicloglish.core.confusion.ConfusionCodec
import com.bicloglish.core.confusion.ConfusionDetector
import com.bicloglish.core.confusion.ConfusionLog
import com.bicloglish.core.confusion.LookAlikes
import com.bicloglish.core.confusion.PairDrill
import com.bicloglish.core.learn.AnswerVerdict
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.study.Deck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ConfusionTest {
    private fun w(id: String, tl: String, en: String) = Entry(id, en, "", tl)
    private val bili = w("bili", "bili", "buy")
    private val bilis = w("bilis", "bilis", "speed")
    private val kumain = w("kumain", "kumain", "eat")
    private val kain = w("kain", "kain", "to eat")
    private val takbo = w("takbo", "takbo", "run")
    private val all = listOf(bili, bilis, kumain, kain, takbo)
    private val index = AnswerIndex(all, Language.TAGALOG)

    @Test
    fun `typing another real word is a confusion`() {
        assertEquals("bilis", ConfusionDetector.detect("bilis", bili, index, emptyList())?.id)
        // A near miss of a word you're learning counts too...
        assertEquals("bilis", ConfusionDetector.detect("bilisz", bili, index, listOf(bilis))?.id)
        // ...but not of a word you're not.
        assertNull(ConfusionDetector.detect("takbox", bili, index, emptyList()))
    }

    @Test
    fun `one letter off is a typo unless it spells another common word`() {
        fun mark(typed: String, common: Boolean = true) = ConfusionDetector.mark(typed, "bili", bili, index, emptyList(), { common })
        assertEquals(AnswerVerdict.WRONG, mark("bilis").check.verdict)
        assertEquals("bilis", mark("bilis").confusedWith?.id)
        assertEquals(AnswerVerdict.CLOSE, mark("bilis", common = false).check.verdict)
        assertEquals(AnswerVerdict.CLOSE, mark("bilo").check.verdict)
        assertEquals(AnswerVerdict.CORRECT, mark("bili").check.verdict)
    }

    @Test
    fun `typos, the right answer and synonyms are not confusions`() {
        assertNull(ConfusionDetector.detect("bili", bili, index, all))
        assertNull(ConfusionDetector.detect("zzz", bili, index, all))
        // kain and kumain both mean eat: a fair answer in the wrong form, not a mix-up.
        assertNull(ConfusionDetector.detect("kain", kumain, index, all))
    }

    @Test
    fun `pairs are counted once whichever way round, and drills are tracked`() {
        var log = ConfusionLog.record(emptyMap(), Deck.TAGALOG, "bili", "bilis", 10)
        log = ConfusionLog.record(log, Deck.TAGALOG, "bilis", "bili", 11)
        val pair = log.values.single()
        assertEquals(2, pair.count)
        assertEquals("bili", pair.firstId)
        assertFalse(pair.isSorted)
        log = ConfusionLog.drilled(log, pair.key, 6, 6, 12)
        log = ConfusionLog.drilled(log, pair.key, 6, 6, 12)
        assertFalse("one day isn't enough", log.values.single().isSorted)
        log = ConfusionLog.drilled(log, pair.key, 6, 6, 13)
        assertTrue(log.values.single().isSorted)
        // Mixing them up again after the drill makes it unsorted again.
        log = ConfusionLog.record(log, Deck.TAGALOG, "bili", "bilis", 13)
        assertFalse(log.values.single().isSorted)
        assertEquals(log, ConfusionCodec.decode(ConfusionCodec.encode(log)))
    }

    @Test
    fun `confusions survive backup and merge`() {
        val log = ConfusionLog.record(emptyMap(), Deck.TAGALOG, "bili", "bilis", 10)
        val data = BackupData(emptySet(), emptyList(), emptyMap(), confusions = log)
        assertEquals(log, BackupCodec.decode(BackupCodec.encode(data)).confusions)
        val other = ConfusionLog.record(ConfusionLog.record(emptyMap(), Deck.TAGALOG, "bili", "bilis", 12), Deck.TAGALOG, "bili", "bilis", 12)
        val merged = data.mergedWith(data.copy(confusions = other)).confusions.values.single()
        assertEquals(2, merged.count)
        assertEquals(12L, merged.lastDay)
    }

    @Test
    fun `look-alikes are found among the words you're learning`() {
        val pairs = LookAlikes.pairs(all, Language.TAGALOG).map { it.first.id to it.second.id }
        assertEquals(listOf("bili" to "bilis"), pairs)
    }

    @Test
    fun `drill asks about both words, both directions, never the same prompt twice in a row`() {
        val qs = PairDrill.build(bili, bilis, Language.TAGALOG, Random(3))
        assertEquals(6, qs.size)
        assertEquals(setOf("bili", "bilis"), qs.map { it.entryId }.toSet())
        assertTrue(qs.any { it.promptLanguage == Language.ENGLISH } && qs.any { it.promptLanguage == Language.TAGALOG })
        qs.forEach { q -> assertEquals(2, q.options.size); assertTrue(q.correct in 0..1) }
        qs.zipWithNext().forEach { (x, y) -> assertFalse(x.prompt == y.prompt) }
        val q = qs.first { it.prompt == "speed" }
        assertEquals("bilis", q.options[q.correct])
    }

    @Test
    fun `pair key is order independent`() {
        assertEquals(ConfusedPair.keyOf(Deck.BIKOL, "a", "b"), ConfusedPair.keyOf(Deck.BIKOL, "b", "a"))
    }
}
