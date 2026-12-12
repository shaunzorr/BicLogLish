package com.bicloglish.core

import com.bicloglish.core.learn.FlashcardDirection
import com.bicloglish.core.learn.FlashcardSession
import com.bicloglish.core.learn.WordOfTheDay
import com.bicloglish.core.model.Entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LearnTest {
    private val cards = listOf(
        Entry("1", "dog", "ayam", "aso"),
        Entry("2", "cat", "ikos", "pusa"),
        Entry("3", "no tagalog", "x", ""),
    )

    @Test
    fun `session skips cards missing the prompt language and requeues misses`() {
        var s = FlashcardSession.start(cards, FlashcardDirection.TAGALOG_TO_BIKOL, Random(1))
        assertEquals(2, s.total)
        val first = s.current
        s = s.reveal().markAgain()
        assertEquals(2, s.remaining)
        assertEquals(first, s.queue.last())
        s = s.markKnown().markKnown()
        assertTrue(s.isFinished)
        assertEquals(2, s.known)
        assertEquals(3, s.attempts)
        assertNull(s.current)
    }

    @Test
    fun `word of the day is stable for a day`() {
        assertEquals(WordOfTheDay.pick(cards, 20000), WordOfTheDay.pick(cards.reversed(), 20000))
        assertNull(WordOfTheDay.pick(emptyList(), 1))
    }
}
