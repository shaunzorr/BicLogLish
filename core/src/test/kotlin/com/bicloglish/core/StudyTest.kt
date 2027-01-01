package com.bicloglish.core

import com.bicloglish.core.model.Entry
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.Fsrs
import com.bicloglish.core.study.Grade
import com.bicloglish.core.study.ReviewQueue
import com.bicloglish.core.study.ReviewState
import com.bicloglish.core.study.ReviewStateCodec
import com.bicloglish.core.study.SrsScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyTest {
    private val today = 20_000L

    @Test
    fun `first answer sets FSRS starting stability`() {
        assertEquals(0, SrsScheduler.review(null, "a", Grade.AGAIN, today).intervalDays)
        assertEquals(1, SrsScheduler.review(null, "a", Grade.HARD, today).intervalDays)
        // You were just shown the word, so it is always checked the next day.
        assertEquals(1, SrsScheduler.review(null, "a", Grade.GOOD, today).intervalDays)
        assertEquals(1, SrsScheduler.review(null, "a", Grade.EASY, today).intervalDays)
        val good = SrsScheduler.review(null, "a", Grade.GOOD, today)
        assertEquals(Fsrs.W[2], good.stability, 1e-9)
        assertTrue(good.difficulty in 1.0..10.0)
    }

    @Test
    fun `good reviews on time grow the interval and again resets it`() {
        var s = SrsScheduler.review(null, "a", Grade.GOOD, today)
        var day = today
        val intervals = mutableListOf(s.intervalDays)
        repeat(4) {
            day += s.intervalDays
            s = SrsScheduler.review(s, "a", Grade.GOOD, day)
            intervals += s.intervalDays
        }
        assertEquals(intervals.sorted(), intervals)
        assertTrue("intervals should grow fast: $intervals", intervals.last() > 30)
        val before = s.stability
        day += s.intervalDays
        s = SrsScheduler.review(s, "a", Grade.AGAIN, day)
        assertEquals(0, s.intervalDays)
        assertEquals(1, s.lapses)
        assertTrue(s.stability < before)
        assertTrue(s.isDue(day))
    }

    @Test
    fun `grades order the next interval and a higher target retention reviews sooner`() {
        var s = SrsScheduler.review(null, "a", Grade.GOOD, today)
        s = SrsScheduler.review(s, "a", Grade.GOOD, today + 3)
        val day = today + 3 + s.intervalDays
        val (hard, good, easy) = listOf(Grade.HARD, Grade.GOOD, Grade.EASY).map { SrsScheduler.review(s, "a", it, day).intervalDays }
        assertTrue("$hard < $good < $easy", hard < good && good < easy)
        val strict = SrsScheduler.review(s, "a", Grade.GOOD, day, retention = 0.95).intervalDays
        val relaxed = SrsScheduler.review(s, "a", Grade.GOOD, day, retention = 0.85).intervalDays
        assertTrue("$strict < $good < $relaxed", strict < good && good < relaxed)
    }

    @Test
    fun `hard answers raise difficulty and stay within bounds`() {
        var s = SrsScheduler.review(null, "a", Grade.GOOD, today)
        val start = s.difficulty
        repeat(30) { s = SrsScheduler.review(s, "a", Grade.AGAIN, today + it) }
        assertTrue(s.difficulty > start)
        assertTrue(s.difficulty <= Fsrs.MAX_DIFFICULTY)
        assertTrue(s.stability > 0)
    }

    @Test
    fun `words scheduled by SM-2 carry over to FSRS`() {
        val old = ReviewState("a", intervalDays = 20, ease = 2.5, dueDay = today, reps = 4, lapses = 0, introducedDay = 0, lastReviewedDay = today - 20)
        val next = SrsScheduler.review(old, "a", Grade.GOOD, today)
        assertTrue("a known word keeps a long interval: ${next.intervalDays}", next.intervalDays > 20)
        assertTrue(next.stability > 20)
    }

    @Test
    fun `queue shows due cards then new cards within the daily allowance`() {
        // Distinct words: look-alikes (bcl3 / bcl4) would not be introduced on the same day.
        val words = listOf("ayam", "ikos", "harong", "tubig", "kakan", "dalan")
        val entries = (1..6).map { Entry("e$it", "en$it", words[it - 1], "") }
        val byId = entries.associateBy { it.id }
        val states = listOf(
            SrsScheduler.review(null, "e1", Grade.HARD, today - 1), // 1 day: due today
            SrsScheduler.review(null, "e2", Grade.EASY, today - 1).copy(dueDay = today + 9), // due later
            SrsScheduler.review(null, "e3", Grade.GOOD, today),     // introduced today, due tomorrow
            SrsScheduler.review(null, "e5", Grade.HARD, today - 1, Deck.TAGALOG), // other deck
        ).associateBy { it.key }
        val plan = ReviewQueue.plan(Deck.BIKOL, byId, states, entries, today, newPerDay = 2)
        assertEquals(listOf("e1"), plan.due.map { it.id })
        assertEquals(listOf("e4"), plan.new.map { it.id }) // 2 allowed minus 1 already introduced today

        // Tagalog deck is independent: e1-e4 are new there, e5 is due
        val tl = ReviewQueue.plan(Deck.TAGALOG, byId, states, entries, today, newPerDay = 2)
        assertEquals(listOf("e5"), tl.due.map { it.id })
        assertEquals(listOf("e1", "e2"), tl.new.map { it.id })
    }

    @Test
    fun `review states round-trip through tsv`() {
        val s = SrsScheduler.review(null, "b-ayam-dog", Grade.GOOD, today)
        val t = SrsScheduler.review(null, "b-ayam-dog", Grade.EASY, today, Deck.TAGALOG)
        assertEquals(mapOf(s.key to s, t.key to t), ReviewStateCodec.decode(ReviewStateCodec.encode(listOf(s, t))))
        // files from before decks existed load into the Bikol deck
        val legacy = "id\tinterval\tease\tdue\treps\tlapses\tintroduced\tlast\nb-x\t1\t2.5\t5\t1\t0\t4\t4\n"
        assertEquals(Deck.BIKOL, ReviewStateCodec.decode(legacy)["bcl:b-x"]?.deck)
    }
}
