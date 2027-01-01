package com.bicloglish.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.bicloglish.app.BicLogLishApp
import com.bicloglish.core.study.Deck
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate

/** Fires a reminder: builds a streak-aware notification, then arms the next occurrence. */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EXTRA_REMINDER_ID, -1)
        if (id < 0) return
        val container = (context.applicationContext as BicLogLishApp).container
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                withTimeoutOrNull(TIMEOUT_MS) {
                    val reminder = container.reminderRepository.reminder(id) ?: return@withTimeoutOrNull
                    container.reminderScheduler.schedule(reminder) // next occurrence
                    if (!reminder.enabled || reminder.decks.isEmpty()) return@withTimeoutOrNull

                    val today = LocalDate.now().toEpochDay()
                    val states = container.studyRepository.loadedStates()
                    val choices = container.studyRepository.loadedChoices()
                    val snapshot = container.dictionaryRepository.snapshot.first { it.isLoaded }
                    val lines = mutableListOf<String>()
                    var allMet = true
                    var bestStreak = 0
                    Deck.entries.filter { it in reminder.decks }.forEach { deck ->
                        val stats = container.progressRepository.currentStats(deck)
                        val studied = snapshot.studied(deck, choices)
                        val due = states.values.count { it.deck == deck && it.isDue(today) && it.entryId in studied }
                        allMet = allMet && stats.todayMet
                        bestStreak = maxOf(bestStreak, stats.current)
                        val status = if (stats.todayMet) "goal done ✓" else "${stats.todayCount}/${stats.target} today"
                        val streak = if (stats.current > 0) " · 🔥 ${stats.current}-day streak" else ""
                        val dueText = if (due > 0) " · $due due" else ""
                        lines += "${deck.label}: $status$streak$dueText"
                    }
                    if (reminder.onlyIfGoalNotMet && allMet) return@withTimeoutOrNull

                    val languages = reminder.decks.sorted().joinToString(" & ") { it.label }
                    val title = when {
                        allMet -> "Nice work today! Fancy a few more $languages cards?"
                        bestStreak > 0 -> "Keep your $languages streak alive 🔥"
                        else -> "Time for some $languages"
                    }
                    ReminderNotifier.show(context, id, title, lines.joinToString("\n"))
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_REMINDER_ID = "reminder_id"
        private const val TIMEOUT_MS = 8_000L
    }
}

/** Alarms are cleared on reboot and app update; this re-arms them. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as BicLogLishApp).container
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                container.reminderRepository.rescheduleAll()
            } finally {
                pending.finish()
            }
        }
    }
}
