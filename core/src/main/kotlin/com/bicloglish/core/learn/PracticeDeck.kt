package com.bicloglish.core.learn

import com.bicloglish.core.model.Entry
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.TroublePolicy
import com.bicloglish.core.study.ReviewState
import kotlin.random.Random

enum class PracticeOrder(val label: String) {
    HARDEST_FIRST("Hardest first"),
    RANDOM("Random"),
}

/** Picks free-practice cards from the words already in a language's review deck. */
object PracticeDeck {

    /** Entries in [deck]'s review schedule, i.e. the words you're currently learning. */
    fun learning(entries: Map<String, Entry>, states: Map<String, ReviewState>, deck: Deck): List<Pair<Entry, ReviewState>> =
        states.values.filter { it.deck == deck }.mapNotNull { s -> entries[s.entryId]?.let { it to s } }

    /** Words on the problem list: the ones to isolate. */
    fun troubling(learning: List<Pair<Entry, ReviewState>>): List<Pair<Entry, ReviewState>> =
        learning.filter { TroublePolicy.isTroubling(it.second) }

    /**
     * Hardest first: most trouble now, most missed ever, then most difficult (FSRS), then shortest interval; ties shuffled.
     * [limit] null or <= 0 means every word.
     */
    fun select(
        learning: List<Pair<Entry, ReviewState>>,
        order: PracticeOrder,
        limit: Int?,
        random: Random = Random.Default,
    ): List<Entry> {
        val shuffled = learning.shuffled(random)
        val ordered = when (order) {
            PracticeOrder.RANDOM -> shuffled
            PracticeOrder.HARDEST_FIRST -> shuffled.sortedWith(
                compareByDescending<Pair<Entry, ReviewState>> { it.second.trouble }
                    .thenByDescending { it.second.misses }
                    .thenByDescending { it.second.difficulty }
                    .thenBy { it.second.intervalDays },
            )
        }
        val picked = if (limit == null || limit <= 0) ordered else ordered.take(limit)
        return picked.map { it.first }
    }
}
