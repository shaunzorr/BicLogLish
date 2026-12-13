package com.bicloglish.app.reminders

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bicloglish.core.reminders.Reminder
import com.bicloglish.core.reminders.ReminderCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.remindersDataStore by preferencesDataStore(name = "reminders")

/** Stores reminders and keeps the alarm schedule in step with every change. */
class ReminderRepository(private val context: Context, private val scheduler: ReminderScheduler) {
    private val key = stringPreferencesKey("reminders")

    val reminders: Flow<List<Reminder>> = context.remindersDataStore.data.map { p ->
        p[key]?.let(ReminderCodec::decode).orEmpty().sortedWith(compareBy({ it.hour }, { it.minute }))
    }

    suspend fun reminder(id: Int): Reminder? = reminders.first().firstOrNull { it.id == id }

    suspend fun add(hour: Int, minute: Int): Reminder {
        val current = reminders.first()
        val reminder = Reminder(id = (current.maxOfOrNull { it.id } ?: 0) + 1, hour = hour, minute = minute)
        save(current + reminder)
        return reminder
    }

    suspend fun update(reminder: Reminder) {
        save(reminders.first().map { if (it.id == reminder.id) reminder else it })
    }

    suspend fun delete(id: Int) {
        scheduler.cancel(id)
        save(reminders.first().filterNot { it.id == id })
    }

    /** Re-arms every alarm, e.g. after a reboot or app update. */
    suspend fun rescheduleAll() {
        reminders.first().forEach(scheduler::schedule)
    }

    private suspend fun save(list: List<Reminder>) {
        context.remindersDataStore.edit { it[key] = ReminderCodec.encode(list) }
        list.forEach(scheduler::schedule)
    }
}
