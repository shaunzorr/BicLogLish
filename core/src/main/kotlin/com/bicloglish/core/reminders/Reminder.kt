package com.bicloglish.core.reminders

import com.bicloglish.core.study.Deck
import java.time.DayOfWeek
import java.time.LocalDateTime

data class Reminder(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    val decks: Set<Deck> = setOf(Deck.BIKOL),
    val enabled: Boolean = true,
    /** Stay quiet when every chosen language has already met today's goal. */
    val onlyIfGoalNotMet: Boolean = true,
) {
    /** Next time this reminder should fire strictly after [now], or null if it never will. */
    fun nextTrigger(now: LocalDateTime): LocalDateTime? {
        if (!enabled || days.isEmpty()) return null
        for (offset in 0L..7L) {
            val date = now.toLocalDate().plusDays(offset)
            if (date.dayOfWeek !in days) continue
            val time = date.atTime(hour, minute)
            if (time.isAfter(now)) return time
        }
        return null
    }

    val timeLabel: String get() = "%02d:%02d".format(hour, minute)
}

/** One reminder per line: id;hour;minute;days(1-7);decks;enabled;onlyIfGoalNotMet */
object ReminderCodec {
    fun encode(reminders: List<Reminder>): String = reminders.joinToString("\n") { r ->
        listOf(
            r.id, r.hour, r.minute,
            r.days.sorted().joinToString(",") { it.value.toString() },
            r.decks.sorted().joinToString(",") { it.code },
            if (r.enabled) 1 else 0,
            if (r.onlyIfGoalNotMet) 1 else 0,
        ).joinToString(";")
    }

    fun decode(text: String): List<Reminder> = text.lines().mapNotNull { line ->
        val c = line.trim().split(';')
        if (c.size < 7) return@mapNotNull null
        runCatching {
            Reminder(
                id = c[0].toInt(),
                hour = c[1].toInt().coerceIn(0, 23),
                minute = c[2].toInt().coerceIn(0, 59),
                days = c[3].split(',').mapNotNull { it.toIntOrNull()?.takeIf { v -> v in 1..7 }?.let(DayOfWeek::of) }.toSet(),
                decks = c[4].split(',').mapNotNull(Deck::fromCode).toSet(),
                enabled = c[5] == "1",
                onlyIfGoalNotMet = c[6] == "1",
            )
        }.getOrNull()
    }
}
