package com.bicloglish.app.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.bicloglish.core.reminders.Reminder
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Arms one alarm per reminder for its next occurrence. Uses inexact "allow while idle" alarms,
 * which need no special permission; Android may deliver them a few minutes late to save battery.
 */
class ReminderScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun schedule(reminder: Reminder) {
        val next = reminder.nextTrigger(LocalDateTime.now())
        if (next == null) {
            cancel(reminder.id)
            return
        }
        val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pendingIntent(reminder.id))
    }

    fun cancel(id: Int) {
        alarmManager.cancel(pendingIntent(id))
    }

    private fun pendingIntent(id: Int): PendingIntent = PendingIntent.getBroadcast(
        context,
        id,
        Intent(context, ReminderReceiver::class.java).putExtra(ReminderReceiver.EXTRA_REMINDER_ID, id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
