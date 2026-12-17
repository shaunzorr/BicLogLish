package com.bicloglish.core.progress

import java.time.DayOfWeek
import java.time.LocalDate

/** A daily goal: [dailyTarget] cards; [restDays] never break a streak (studying on them still counts). */
data class StreakGoal(
    val dailyTarget: Int = 10,
    val restDays: Set<DayOfWeek> = emptySet(),
)

enum class DayStatus { MET, PARTIAL, MISSED, REST, SHIELDED, TODAY_PENDING }

data class DayCell(val day: Long, val count: Int, val status: DayStatus)

data class StreakStats(
    val current: Int,
    val best: Int,
    val todayCount: Int,
    val target: Int,
    /** Oldest first, ending today. */
    val history: List<DayCell>,
) {
    val todayMet: Boolean get() = todayCount >= target
}

object StreakCalculator {

    /**
     * Today never breaks a streak: until midnight it is "pending". A missed day breaks the streak
     * unless it is a rest day.
     */
    fun compute(
        counts: Map<Long, Int>,
        goal: StreakGoal,
        today: Long,
        historyDays: Int = 35,
        /** Days saved by a streak shield: they keep the streak alive like rest days. */
        shielded: Set<Long> = emptySet(),
    ): StreakStats {
        val target = goal.dailyTarget.coerceAtLeast(1)
        fun count(d: Long) = counts[d] ?: 0
        fun met(d: Long) = count(d) >= target
        fun rest(d: Long) = d in shielded || LocalDate.ofEpochDay(d).dayOfWeek in goal.restDays
        val earliest = minOf(counts.keys.minOrNull() ?: today, today)

        var current = if (met(today)) 1 else 0
        var d = today - 1
        while (d >= earliest) {
            when {
                met(d) -> current++
                rest(d) -> Unit
                else -> break
            }
            d--
        }

        var best = 0
        var run = 0
        for (day in earliest..today) {
            when {
                met(day) -> { run++; best = maxOf(best, run) }
                rest(day) || day == today -> Unit
                else -> run = 0
            }
        }
        best = maxOf(best, current)

        val history = ((today - historyDays + 1)..today).map { day ->
            val n = count(day)
            val status = when {
                n >= target -> DayStatus.MET
                day == today -> DayStatus.TODAY_PENDING
                day in shielded -> DayStatus.SHIELDED
                n > 0 -> DayStatus.PARTIAL
                rest(day) -> DayStatus.REST
                else -> DayStatus.MISSED
            }
            DayCell(day, n, status)
        }
        return StreakStats(current, best, count(today), target, history)
    }
}
