package com.bicloglish.core

import com.bicloglish.core.learn.PracticeDeck
import com.bicloglish.core.learn.WordOfTheDay
import com.bicloglish.core.model.Entry
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.PracticeLadder
import com.bicloglish.core.study.ReviewState
import com.bicloglish.core.study.StepOutcome
import com.bicloglish.core.study.StudySitting
import com.bicloglish.core.study.StudyStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LearnTest {
    private val cards = listOf(
        Entry("1", "dog", "ayam", "aso"),
        Entry("2", "cat", "ikos", "pusa"),
        Entry("3", "no tagalog", "x", ""),
    )

    private fun state(id: String, misses: Int = 0, trouble: Int = misses, streak: Int = 3, reps: Int = 3, interval: Int = 5) =
        ReviewState(id, interval, 2.5, 0, reps, 0, 0, 0, Deck.TAGALOG, misses, streak, trouble = trouble)

    @Test
    fun `word of the day is stable for a day`() {
        assertEquals(WordOfTheDay.pick(cards, 20000), WordOfTheDay.pick(cards.reversed(), 20000))
        assertNull(WordOfTheDay.pick(emptyList(), 1))
    }

    @Test
    fun `practice starts each word from how much trouble it has given you`() {
        assertEquals(StudyStep.MEET, PracticeLadder.firstStep(null, false, true))
        assertEquals(StudyStep.RESCUE, PracticeLadder.firstStep(state("w", misses = 5, streak = 0), false, true))
        assertEquals(StudyStep.CHOOSE, PracticeLadder.firstStep(state("w", misses = 2), false, true))
        assertEquals(StudyStep.CHOOSE, PracticeLadder.firstStep(state("w", reps = 0), false, true))
        assertEquals(StudyStep.CONTEXT, PracticeLadder.firstStep(state("w", interval = 30), false, true))
        assertEquals(StudyStep.RECALL, PracticeLadder.firstStep(state("w", interval = 30), false, false))
        assertEquals(StudyStep.RECALL, PracticeLadder.firstStep(state("w"), false, true))
    }

    @Test
    fun `a practice sitting climbs the same ladder and keeps the given order`() {
        val words = cards.take(2)
        val states = mapOf(
            ReviewState.keyOf(Deck.TAGALOG, "1") to state("1", misses = 3),
            ReviewState.keyOf(Deck.TAGALOG, "2") to state("2"),
        )
        var s = StudySitting.start(words, emptyList(), states, Deck.TAGALOG, PracticeLadder::firstStep) { false }
        assertEquals(listOf(StudyStep.CHOOSE, StudyStep.RECALL), s.queue.map { it.step })
        s = s.advance(StepOutcome.CORRECT) // troubling word recognised: recall comes later
        assertEquals("2", s.current!!.entry.id)
        s = s.advance(StepOutcome.CORRECT).advance(StepOutcome.CORRECT)
        assertTrue(s.isFinished)
    }

    @Test
    fun `troubling words can be practised on their own`() {
        val learning = listOf(cards[0] to state("1", misses = 2), cards[1] to state("2", misses = 1))
        assertEquals(listOf("1"), PracticeDeck.troubling(learning).map { it.first.id })
    }
}
