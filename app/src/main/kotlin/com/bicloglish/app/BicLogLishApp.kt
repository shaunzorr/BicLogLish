package com.bicloglish.app

import android.app.Application
import com.bicloglish.app.crash.CrashLog
import com.bicloglish.app.di.AppContainer
import com.bicloglish.app.reminders.ReminderNotifier
import kotlinx.coroutines.launch

open class BicLogLishApp : Application() {
    lateinit var container: AppContainer
        private set

    /** Installed first, so even a crash while starting up is captured. */
    lateinit var crashLog: CrashLog
        private set

    override fun onCreate() {
        super.onCreate()
        crashLog = CrashLog(this).also { it.install() }
        container = AppContainer(this, crashLog)
        ReminderNotifier.createChannel(this)
        // Cheap and idempotent: makes sure alarms exist even if the system dropped them.
        container.scope.launch { container.reminderRepository.rescheduleAll() }
        // Spend streak shields on a missed yesterday before anyone sees a broken streak.
        container.scope.launch { container.progressRepository.reconcileShields() }
    }
}
