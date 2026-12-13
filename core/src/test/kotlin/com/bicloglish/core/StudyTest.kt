package com.bicloglish.core

import com.bicloglish.core.model.Entry
import com.bicloglish.core.study.Grade
import com.bicloglish.core.study.ReviewQueue
import com.bicloglish.core.study.ReviewStateCodec
import com.bicloglish.core.study.SrsScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyTest {
    private val today = 20_000L

    @Test
    fun `good reviews grow the interval and again resets it`() {
        var s = SrsScheduler.review(null, "a", Grade.GOOD, today)
        assertEquals(1, s.intervalDays)
        assertEquals(today + 1, s.dueDay)
        s = SrsScheduler.review(s, "a", Grade.GOOD, today + 1)
        assertEquals(3, s.intervalDays)
        s = SrsScheduler.review(s, "a", Grade.GOOD, today + 4)
        assertEquals(8, s.intervalDays) // 3 * 2.5 rounded
        s = SrsScheduler.review(s, "a", Grade.AGAIN, today + 12)
        assertEquals(0, s.intervalDays)
        assertEquals(1, s.lapses)
        assertTrue(s.ease < SrsScheduler.START_EASE)
        assertTrue(s.isDue(today + 12))
    }

    @Test
    fun `ease is clamped`() {
        var s = SrsScheduler.review(null, "a", Grade.GOOD, today)
        repeat(20) { s = SrsScheduler.review(s, "a", Grade.AGAIN, today) }
        assertEquals(SrsScheduler.MIN_EASE, s.ease, 1e-9)
    }

    @Test
    fun `queue shows due cards then new cards within the daily allowance`() {
        val entries = (1..6).map { Entry("e$it", "en$it", "bcl$it", "") }
        val byId = entries.associateBy { it.id }
        val states = mapOf(
            "e1" to SrsScheduler.review(null, "e1", Grade.GOOD, today - 1), // due today
            "e2" to SrsScheduler.review(null, "e2", Grade.EASY, today - 1), // due later
            "e3" to SrsScheduler.review(null, "e3", Grade.GOOD, today),     // introduced today, due tomorrow
        )
        val plan = ReviewQueue.plan(byId, states, entries, today, newPerDay = 2)
        assertEquals(listOf("e1"), plan.due.map { it.id })
        assertEquals(listOf("e4"), plan.new.map { it.id }) // 2 allowed minus 1 already introduced today
    }

    @Test
    fun `review states round-trip through tsv`() {
        val s = SrsScheduler.review(null, "b-ayam-dog", Grade.GOOD, today)
        assertEquals(mapOf(s.entryId to s), ReviewStateCodec.decode(ReviewStateCodec.encode(listOf(s))))
    }
}
