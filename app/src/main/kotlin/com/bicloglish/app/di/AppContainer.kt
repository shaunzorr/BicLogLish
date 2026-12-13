package com.bicloglish.app.di

import android.content.Context
import com.bicloglish.app.data.ActivityStore
import com.bicloglish.app.data.AssetDictionaryDataSource
import com.bicloglish.app.data.ProgressRepository
import com.bicloglish.app.reminders.ReminderRepository
import com.bicloglish.app.reminders.ReminderScheduler
import com.bicloglish.app.data.BackupRepository
import com.bicloglish.app.data.GrammarRepository
import com.bicloglish.app.data.ReviewStore
import com.bicloglish.app.data.StudyRepository
import com.bicloglish.app.data.DefaultDictionaryRepository
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.data.FavoritesStore
import com.bicloglish.app.data.UserEntryStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Manual dependency container; one instance per process, owned by [com.bicloglish.app.BicLogLishApp]. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val dictionaryRepository: DictionaryRepository = DefaultDictionaryRepository(
        builtInSource = AssetDictionaryDataSource(appContext),
        userEntryStore = UserEntryStore(appContext),
        favoritesStore = FavoritesStore(appContext),
        scope = appScope,
    )

    val studyRepository = StudyRepository(appContext, ReviewStore(appContext), ActivityStore(appContext), appScope)

    val progressRepository = ProgressRepository(appContext, studyRepository)

    val reminderScheduler = ReminderScheduler(appContext)

    val reminderRepository = ReminderRepository(appContext, reminderScheduler)

    val grammarRepository = GrammarRepository(appContext)

    /** App-wide scope for fire-and-forget work such as re-arming reminders. */
    val scope: CoroutineScope get() = appScope

    val backupRepository = BackupRepository(appContext, dictionaryRepository, studyRepository, appScope)
}
