package com.bicloglish.core.learn

import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.PartOfSpeech

object WordOfTheDay {
    /** Deterministic pick for a given day, so the word stays the same all day. Prefers single words over phrases. */
    fun pick(entries: List<Entry>, epochDay: Long): Entry? {
        // Bikol words only: the word of the day is shown as Bikol, and Tagalog-only entries have none.
        val bikol = entries.filter { it.bikol.isNotBlank() }
        val pool = bikol.filter { it.partOfSpeech != PartOfSpeech.PHRASE }.ifEmpty { bikol }
        if (pool.isEmpty()) return null
        val sorted = pool.sortedBy { it.id }
        val mixed = (epochDay * 2654435761L) xor (epochDay ushr 7)
        return sorted[Math.floorMod(mixed, sorted.size.toLong()).toInt()]
    }
}
