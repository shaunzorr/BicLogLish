package com.bicloglish.core.game

import com.bicloglish.core.progress.StreakCalculator
import com.bicloglish.core.progress.StreakGoal
import java.time.LocalDate

/**
 * Spends shields on missed days so a streak survives. Only a run of missed days ending yesterday
 * is covered, all or nothing, and only if there was a streak to save.
 */
object StreakShields {
    private const val LOOKBACK_DAYS = 7

    /** The days to shield now (empty if none can or should be). */
    fun daysToShield(counts: Map<Long, Int>, goal: StreakGoal, today: Long, shielded: Set<Long>, available: Int): Set<Long> {
        if (available <= 0) return emptySet()
        val target = goal.dailyTarget.coerceAtLeast(1)
        fun met(d: Long) = (counts[d] ?: 0) >= target
        fun rest(d: Long) = LocalDate.ofEpochDay(d).dayOfWeek in goal.restDays

        val missed = mutableListOf<Long>()
        var d = today - 1
        while (d >= today - LOOKBACK_DAYS && !met(d) && d !in shielded) {
            if (!rest(d)) missed += d
            d--
        }
        if (missed.isEmpty() || missed.size > available) return emptySet()
        // The day before the gap must belong to a live streak.
        val before = StreakCalculator.compute(counts, goal, d, historyDays = 1, shielded = shielded)
        val alive = met(d) || (d in shielded && before.current > 0)
        return if (alive && before.current > 0) missed.toSet() else emptySet()
    }
}
