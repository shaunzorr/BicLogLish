package com.bicloglish.core.progress

import com.bicloglish.core.study.Deck

/** Number of cards answered per deck per day (epoch day). Drives goals and streaks. */
data class ActivityLog(val counts: Map<Deck, Map<Long, Int>> = emptyMap()) {

    fun countsFor(deck: Deck): Map<Long, Int> = counts[deck].orEmpty()

    fun count(deck: Deck, day: Long): Int = countsFor(deck)[day] ?: 0

    fun plus(deck: Deck, day: Long, n: Int = 1): ActivityLog {
        val deckCounts = countsFor(deck)
        return ActivityLog(counts + (deck to (deckCounts + (day to (deckCounts[day] ?: 0) + n))))
    }

    /** Per deck and day, keeps the higher count (the same day studied on two phones isn't double-counted). */
    fun mergedWith(other: ActivityLog): ActivityLog = ActivityLog(
        (counts.keys + other.counts.keys).associateWith { deck ->
            val a = countsFor(deck)
            val b = other.countsFor(deck)
            (a.keys + b.keys).associateWith { day -> maxOf(a[day] ?: 0, b[day] ?: 0) }
        }
    )

    val isEmpty: Boolean get() = counts.values.all { it.isEmpty() }

    companion object {
        val EMPTY = ActivityLog()
    }
}

object ActivityCodec {
    fun encode(log: ActivityLog): String = buildString {
        appendLine("deck\tday\tcount")
        log.counts.toSortedMap().forEach { (deck, days) ->
            days.toSortedMap().forEach { (day, n) -> appendLine("${deck.code}\t$day\t$n") }
        }
    }

    fun decode(text: String): ActivityLog {
        var log = ActivityLog.EMPTY
        text.lineSequence().drop(1).map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
            val c = line.split('\t')
            val deck = c.getOrNull(0)?.let(Deck::fromCode) ?: return@forEach
            val day = c.getOrNull(1)?.toLongOrNull() ?: return@forEach
            val n = c.getOrNull(2)?.toIntOrNull() ?: return@forEach
            log = log.plus(deck, day, n)
        }
        return log
    }
}
