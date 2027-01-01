package com.bicloglish.core.confusion

import com.bicloglish.core.study.Deck

/**
 * Two words you mix up in a deck. Recorded when you type one while the answer was the other; drilled
 * side by side until you can tell them apart. The ids are stored sorted, so (a, b) and (b, a) are one pair.
 */
data class ConfusedPair(
    val deck: Deck,
    val firstId: String,
    val secondId: String,
    /** Times you typed one for the other. */
    val count: Int,
    val lastDay: Long,
    /** Drills done, and the last one's score. */
    val drills: Int = 0,
    val lastDrillDay: Long = NEVER,
    val lastScore: Int = 0,
    val lastTotal: Int = 0,
    /** Different days in a row with a perfect drill since the last mix-up. */
    val cleanDays: Int = 0,
) {
    val key: String get() = keyOf(deck, firstId, secondId)

    fun other(id: String): String = if (id == firstId) secondId else firstId

    /** Perfect drills on [CLEAN_DAYS] different days since the last mix-up: you can tell them apart now. */
    val isSorted: Boolean get() = cleanDays >= CLEAN_DAYS

    companion object {
        const val NEVER = -1L
        const val CLEAN_DAYS = 2

        fun keyOf(deck: Deck, a: String, b: String): String {
            val (x, y) = sorted(a, b)
            return "${deck.code}:$x|$y"
        }

        fun of(deck: Deck, a: String, b: String, count: Int, day: Long): ConfusedPair {
            val (x, y) = sorted(a, b)
            return ConfusedPair(deck, x, y, count, day)
        }

        private fun sorted(a: String, b: String) = if (a <= b) a to b else b to a
    }
}

/** Your confused pairs, keyed by [ConfusedPair.key]. */
object ConfusionLog {
    fun record(log: Map<String, ConfusedPair>, deck: Deck, a: String, b: String, day: Long): Map<String, ConfusedPair> {
        if (a == b) return log
        val key = ConfusedPair.keyOf(deck, a, b)
        val existing = log[key]
        val next = existing?.copy(count = existing.count + 1, lastDay = day, cleanDays = 0) ?: ConfusedPair.of(deck, a, b, 1, day)
        return log + (key to next)
    }

    fun drilled(log: Map<String, ConfusedPair>, key: String, score: Int, total: Int, day: Long): Map<String, ConfusedPair> {
        val pair = log[key] ?: return log
        val cleanDays = when {
            score < total -> 0
            pair.cleanDays > 0 && pair.lastDrillDay == day -> pair.cleanDays
            else -> pair.cleanDays + 1
        }
        return log + (key to pair.copy(cleanDays = cleanDays, drills = pair.drills + 1, lastDrillDay = day, lastScore = score, lastTotal = total))
    }

    /** Combines two logs (backup restore): the bigger count and the later day win. */
    fun merge(mine: Map<String, ConfusedPair>, theirs: Map<String, ConfusedPair>): Map<String, ConfusedPair> =
        (mine.keys + theirs.keys).associateWith { key ->
            val a = mine[key]
            val b = theirs[key]
            when {
                a == null -> b!!
                b == null -> a
                else -> {
                    val drill = if (b.lastDrillDay > a.lastDrillDay) b else a
                    a.copy(
                        count = maxOf(a.count, b.count),
                        lastDay = maxOf(a.lastDay, b.lastDay),
                        drills = maxOf(a.drills, b.drills),
                        lastDrillDay = drill.lastDrillDay,
                        lastScore = drill.lastScore,
                        lastTotal = drill.lastTotal,
                        cleanDays = if (b.lastDay > a.lastDay) b.cleanDays else if (a.lastDay > b.lastDay) a.cleanDays else drill.cleanDays,
                    )
                }
            }
        }
}

/** TSV persistence for confused pairs. */
object ConfusionCodec {
    private val header = listOf("deck", "first", "second", "count", "last", "drills", "drill_day", "score", "total", "clean_days")

    fun encode(log: Map<String, ConfusedPair>): String = buildString {
        appendLine(header.joinToString("\t"))
        log.values.sortedBy { it.key }.forEach { p ->
            appendLine(
                listOf(p.deck.code, p.firstId, p.secondId, p.count, p.lastDay, p.drills, p.lastDrillDay, p.lastScore, p.lastTotal, p.cleanDays)
                    .joinToString("\t"),
            )
        }
    }

    fun decode(text: String): Map<String, ConfusedPair> {
        val lines = text.lineSequence().map { it.trimEnd('\r') }.filter { it.isNotBlank() }.toList()
        if (lines.isEmpty()) return emptyMap()
        val col = lines.first().split('\t').withIndex().associate { (i, name) -> name.trim() to i }
        return lines.drop(1).mapNotNull { line ->
            val c = line.split('\t')
            fun cell(name: String) = col[name]?.let { c.getOrNull(it) }?.trim().orEmpty()
            runCatching {
                ConfusedPair.of(Deck.fromCode(cell("deck"))!!, cell("first"), cell("second"), cell("count").toInt(), cell("last").toLong())
                    .copy(
                        drills = cell("drills").toIntOrNull() ?: 0,
                        lastDrillDay = cell("drill_day").toLongOrNull() ?: ConfusedPair.NEVER,
                        lastScore = cell("score").toIntOrNull() ?: 0,
                        lastTotal = cell("total").toIntOrNull() ?: 0,
                        cleanDays = cell("clean_days").toIntOrNull() ?: 0,
                    )
            }.getOrNull()?.takeIf { it.firstId.isNotEmpty() && it.secondId.isNotEmpty() }
        }.associateBy { it.key }
    }
}
