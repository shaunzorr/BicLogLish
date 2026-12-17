package com.bicloglish.core.game

import kotlin.math.pow
import kotlin.math.roundToInt

/** A title earned at [minLevel]. */
data class Rank(val minLevel: Int, val title: String, val meaning: String)

/** Where a total XP puts you: level, and progress through it. */
data class LevelProgress(val level: Int, val xpIntoLevel: Int, val xpForLevel: Int, val rank: Rank) {
    val fraction: Float get() = if (xpForLevel <= 0) 1f else xpIntoLevel.toFloat() / xpForLevel
    val xpToNext: Int get() = xpForLevel - xpIntoLevel
}

object Levels {
    const val MAX_LEVEL = 99

    val ranks = listOf(
        Rank(1, "Bisita", "visitor"),
        Rank(5, "Baguhan", "newcomer"),
        Rank(10, "Estudyante", "student"),
        Rank(15, "Biyahero", "traveller"),
        Rank(20, "Kaibigan", "friend"),
        Rank(25, "Kababayan", "fellow local"),
        Rank(30, "Maestro", "master"),
        Rank(40, "Bayani", "hero"),
        Rank(50, "Alamat", "legend"),
        Rank(60, "Mayon Master", "the summit"),
    )

    /** XP needed to go from [level] to the next one. Grows gently so levels keep coming. */
    fun xpForLevel(level: Int): Int = (120 * level.toDouble().pow(1.35)).roundToInt()

    fun progress(totalXp: Int): LevelProgress {
        var level = 1
        var remaining = totalXp.coerceAtLeast(0)
        while (level < MAX_LEVEL && remaining >= xpForLevel(level)) {
            remaining -= xpForLevel(level)
            level++
        }
        return LevelProgress(level, remaining, xpForLevel(level), rankFor(level))
    }

    fun levelOf(totalXp: Int): Int = progress(totalXp).level

    fun rankFor(level: Int): Rank = ranks.last { level >= it.minLevel }
}
