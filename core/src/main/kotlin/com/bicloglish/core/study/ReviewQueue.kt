package com.bicloglish.core.study

import com.bicloglish.core.model.Entry

/** Builds today's review list: every due card, then new cards up to the daily allowance. */
object ReviewQueue {

    data class Plan(val due: List<Entry>, val new: List<Entry>) {
        val all: List<Entry> get() = due + new
    }

    /**
     * @param states all review states (any deck), keyed by [ReviewState.key]
     * @param newCandidates entries eligible to be introduced, in priority order
     * @param newPerDay how many new cards may be introduced per day (cards already introduced today count)
     */
    fun plan(
        deck: Deck,
        allEntries: Map<String, Entry>,
        states: Map<String, ReviewState>,
        newCandidates: List<Entry>,
        today: Long,
        newPerDay: Int,
    ): Plan {
        val deckStates = states.values.filter { it.deck == deck }
        val due = deckStates
            .filter { it.isDue(today) }
            .sortedWith(compareBy<ReviewState> { it.dueDay }.thenBy { it.entryId })
            .mapNotNull { allEntries[it.entryId] }
        val introducedToday = deckStates.count { it.introducedDay == today }
        val allowance = (newPerDay - introducedToday).coerceAtLeast(0)
        val new = newCandidates.asSequence()
            .filter { ReviewState.keyOf(deck, it.id) !in states }
            .distinctBy { it.id }
            .take(allowance)
            .toList()
        return Plan(due, new)
    }
}
