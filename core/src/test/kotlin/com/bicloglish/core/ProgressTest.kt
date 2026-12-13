package com.bicloglish.core

import com.bicloglish.core.progress.ActivityCodec
import com.bicloglish.core.progress.ActivityLog
import com.bicloglish.core.progress.DayStatus
import com.bicloglish.core.progress.StreakCalculator
import com.bicloglish.core.progress.StreakGoal
import com.bicloglish.core.reminders.Reminder
import com.bicloglish.core.reminders.ReminderCodec
import com.bicloglish.core.study.Deck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

class ProgressTest {
    // 2026-12-14 is a Monday
    private val monday = LocalDate.of(2026, 12, 14).toEpochDay()
    private val goal = StreakGoal(dailyTarget = 10)

    @Test
    fun `today pending does not break the streak`() {
        val counts = mapOf(monday - 2 to 10, monday - 1 to 12, monday to 3)
        val s = StreakCalculator.compute(counts, goal, monday)
        assertEquals(2, s.current)
        assertEquals(DayStatus.TODAY_PENDING, s.history.last().status)
        assertEquals(3, s.todayCount)
    }

    @Test
    fun `meeting today extends the streak and a missed day breaks it`() {
        val counts = mapOf(monday - 4 to 10, monday - 2 to 10, monday - 1 to 10, monday to 10)
        val s = StreakCalculator.compute(counts, goal, monday)
        assertEquals(3, s.current)
        assertEquals(3, s.best)
    }

    @Test
    fun `rest days bridge the streak`() {
        // Fri, (Sat rest, Sun rest), Mon
        val counts = mapOf(monday - 3 to 10, monday to 10)
        val withRest = StreakCalculator.compute(counts, goal.copy(restDays = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)), monday)
        assertEquals(2, withRest.current)
        assertEquals(DayStatus.REST, withRest.history[withRest.history.size - 2].status)
        assertEquals(1, StreakCalculator.compute(counts, goal, monday).current)
    }

    @Test
    fun `best streak remembers the longest run`() {
        val counts = (monday - 20..monday - 15).associateWith { 10 } + mapOf(monday - 1 to 10)
        val s = StreakCalculator.compute(counts, goal, monday)
        assertEquals(1, s.current)
        assertEquals(6, s.best)
    }

    @Test
    fun `activity log adds, merges and round-trips`() {
        val log = ActivityLog.EMPTY.plus(Deck.BIKOL, 5).plus(Deck.BIKOL, 5).plus(Deck.TAGALOG, 6, 4)
        assertEquals(2, log.count(Deck.BIKOL, 5))
        assertEquals(log, ActivityCodec.decode(ActivityCodec.encode(log)))
    }

    @Test
    fun `reminder finds the next allowed day and time`() {
        val r = Reminder(1, 19, 30, days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY))
        val mondayMorning = LocalDateTime.of(2026, 12, 14, 8, 0)
        assertEquals(LocalDateTime.of(2026, 12, 14, 19, 30), r.nextTrigger(mondayMorning))
        val mondayNight = LocalDateTime.of(2026, 12, 14, 20, 0)
        assertEquals(LocalDateTime.of(2026, 12, 16, 19, 30), r.nextTrigger(mondayNight))
        assertNull(r.copy(enabled = false).nextTrigger(mondayMorning))
        assertNull(r.copy(days = emptySet()).nextTrigger(mondayMorning))
    }

    @Test
    fun `reminders round-trip`() {
        val list = listOf(
            Reminder(1, 7, 5, setOf(DayOfWeek.MONDAY), setOf(Deck.BIKOL, Deck.TAGALOG), enabled = false, onlyIfGoalNotMet = false),
            Reminder(2, 21, 0),
        )
        assertEquals(list, ReminderCodec.decode(ReminderCodec.encode(list)))
    }
}
