package com.bicloglish.app.di

import android.content.Context
import com.bicloglish.app.data.ActivityStore
import com.bicloglish.app.data.AssetDictionaryDataSource
import com.bicloglish.app.data.ProgressRepository
import com.bicloglish.app.reminders.ReminderRepository
import com.bicloglish.app.reminders.ReminderScheduler
import com.bicloglish.app.data.BackupRepository
import com.bicloglish.app.data.GrammarRepository
import com.bicloglish.app.data.MemoryHookRepository
import com.bicloglish.app.data.ConfusionRepository
import com.bicloglish.app.game.ConfusionTracker
import com.bicloglish.app.data.ReviewStore
import com.bicloglish.app.data.StudyChoicesStore
import com.bicloglish.app.data.StudyRepository
import com.bicloglish.app.data.DefaultDictionaryRepository
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.data.FavoritesStore
import com.bicloglish.app.data.UserEntryStore
import com.bicloglish.app.BuildConfig
import com.bicloglish.app.audio.Speaker
import com.bicloglish.app.audio.Haptics
import com.bicloglish.app.audio.SoundFx
import com.bicloglish.app.game.AnswerRecorder
import com.bicloglish.app.game.Feedback
import com.bicloglish.app.game.GameRepository
import com.bicloglish.app.game.GameSettingsRepository
import com.bicloglish.app.game.GameStore
import com.bicloglish.app.update.ApkDownloader
import com.bicloglish.app.update.ApkInstaller
import com.bicloglish.app.update.ReleaseSource
import com.bicloglish.app.update.UpdateRepository
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import com.bicloglish.app.crash.CrashLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Manual dependency container; one instance per process, owned by [com.bicloglish.app.BicLogLishApp]. */
class AppContainer(context: Context, val crashLog: CrashLog) {
    private val appContext = context.applicationContext

    // Background work must never take the app down: failures are logged for the crash report instead.
    private val appScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default +
            CoroutineExceptionHandler { _, error -> crashLog.recordCaught("background work", error) },
    )

    val dictionaryRepository: DictionaryRepository = DefaultDictionaryRepository(
        builtInSource = AssetDictionaryDataSource(appContext),
        userEntryStore = UserEntryStore(appContext),
        favoritesStore = FavoritesStore(appContext),
        scope = appScope,
    )

    val studyRepository = StudyRepository(appContext, ReviewStore(appContext), ActivityStore(appContext), StudyChoicesStore(appContext), appScope)

    val gameRepository = GameRepository(GameStore(appContext), appScope)

    /** Memory hooks you write for words you find hard. */
    val memoryHookRepository = MemoryHookRepository(appContext, appScope)

    /** Word pairs you mix up, and the check that spots them in typed answers. */
    val confusionRepository = ConfusionRepository(appContext, appScope)
    val confusionTracker = ConfusionTracker(dictionaryRepository, studyRepository, confusionRepository)

    val progressRepository = ProgressRepository(appContext, studyRepository, gameRepository)

    /** Records answers into the schedule, the daily goal and the game layer, in one place. */
    val answerRecorder = AnswerRecorder(studyRepository, progressRepository, gameRepository)

    val gameSettingsRepository = GameSettingsRepository(appContext)

    /** Sound effects and haptics, gated by the player's settings. */
    val feedback = Feedback(SoundFx(appContext), Haptics(appContext), gameSettingsRepository, appScope)

    val reminderScheduler = ReminderScheduler(appContext)

    val reminderRepository = ReminderRepository(appContext, reminderScheduler)

    val grammarRepository = GrammarRepository(appContext)

    /** App-wide scope for fire-and-forget work such as re-arming reminders. */
    val scope: CoroutineScope get() = appScope

    val backupRepository = BackupRepository(appContext, dictionaryRepository, studyRepository, gameRepository, memoryHookRepository, confusionRepository, appScope)

    /** Text-to-speech for Tagalog and English. */
    val speaker = Speaker(appContext)

    val updateRepository = UpdateRepository(
        context = appContext,
        source = ReleaseSource(BuildConfig.UPDATE_REPO),
        downloader = ApkDownloader(appContext),
        installer = ApkInstaller(appContext),
        currentVersionCode = BuildConfig.VERSION_CODE,
        assetName = BuildConfig.UPDATE_ASSET,
        scope = appScope,
    )
}
