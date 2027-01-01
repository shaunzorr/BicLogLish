package com.bicloglish.core.study

import com.bicloglish.core.learn.AnswerChecker
import com.bicloglish.core.model.Entry
import com.bicloglish.core.search.TextDistance

/**
 * Builds today's review list: every due card, then new cards up to the daily allowance.
 * New words that look like another word being introduced today (bili / bilis) wait for another day:
 * similar words learned together interfere with each other, apart they don't.
 */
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
            .sortedWith(compareBy<ReviewState> { it.dueDay }.thenBy { "$today:${it.entryId}".hashCode() * MIX })
            .mapNotNull { allEntries[it.entryId] }
        val introducedToday = deckStates.count { it.introducedDay == today }
        val allowance = (newPerDay - introducedToday).coerceAtLeast(0)
        val introducedTodayKeys = deckStates.filter { it.introducedDay == today }
            .mapNotNull { allEntries[it.entryId] }
            .flatMap { keys(it, deck) }
        val pickedKeys = introducedTodayKeys.toMutableList()
        val new = mutableListOf<Entry>()
        for (candidate in newCandidates) {
            if (new.size >= allowance) break
            if (ReviewState.keyOf(deck, candidate.id) in states || new.any { it.id == candidate.id }) continue
            val mine = keys(candidate, deck)
            if (mine.any { k -> pickedKeys.any { TextDistance.looksAlike(k, it) } }) continue
            new += candidate
            pickedKeys += mine
        }
        return Plan(due, new)
    }

    /** Scrambles the order within a day; sorting by id put look-alikes (spelled alike) next to each other. */
    private const val MIX = -1640531527

    private fun keys(entry: Entry, deck: Deck): List<String> =
        AnswerChecker.acceptedAnswers(entry.text(deck.language)).map(AnswerChecker::key).filter { it.length >= 3 }
}
