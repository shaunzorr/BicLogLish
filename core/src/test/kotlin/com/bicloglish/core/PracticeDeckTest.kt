package com.bicloglish.core

import com.bicloglish.core.learn.PracticeDeck
import com.bicloglish.core.learn.PracticeOrder
import com.bicloglish.core.model.Entry
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.ReviewState
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class PracticeDeckTest {
    private fun e(id: String) = Entry(id = id, english = id, bikol = id, tagalog = id)
    private fun s(id: String, lapses: Int, difficulty: Double = 5.0, deck: Deck = Deck.BIKOL) =
        ReviewState(id, intervalDays = 3, ease = 2.5, dueDay = 0, reps = 1, lapses = lapses, introducedDay = 0, lastReviewedDay = 0, deck = deck, misses = lapses, difficulty = difficulty)

    private val entries = listOf("a", "b", "c", "d").associateWith(::e)
    private val states = listOf(s("a", 0), s("b", 5), s("c", 2, difficulty = 9.0), s("d", 2, difficulty = 6.0), s("a", 9, deck = Deck.TAGALOG))
        .associateBy { it.key }

    @Test fun onlyWordsInTheChosenDeck() {
        val learning = PracticeDeck.learning(entries, states, Deck.BIKOL)
        assertEquals(setOf("a", "b", "c", "d"), learning.map { it.first.id }.toSet())
        assertEquals(listOf("a"), PracticeDeck.learning(entries, states, Deck.TAGALOG).map { it.first.id })
    }

    @Test fun hardestFirstThenLimit() {
        val learning = PracticeDeck.learning(entries, states, Deck.BIKOL)
        val picked = PracticeDeck.select(learning, PracticeOrder.HARDEST_FIRST, limit = 3, random = Random(1))
        assertEquals(listOf("b", "c", "d"), picked.map { it.id })
        assertEquals(4, PracticeDeck.select(learning, PracticeOrder.RANDOM, limit = null).size)
    }
}
