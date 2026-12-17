package com.bicloglish.app.update

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bicloglish.core.update.AvailableUpdate
import com.bicloglish.core.update.UpdatePolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

private val Context.updateDataStore by preferencesDataStore(name = "updates")

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val checkedAt: Long) : UpdateState
    data class Available(val update: AvailableUpdate) : UpdateState
    data class Downloading(val update: AvailableUpdate, val progress: Float) : UpdateState
    data class ReadyToInstall(val update: AvailableUpdate, val apk: File) : UpdateState
    data class Failed(val message: String, val update: AvailableUpdate? = null) : UpdateState
}

/**
 * Checks GitHub for a newer build, downloads it and hands it to the system installer.
 * The installer always asks the user to confirm, so nothing updates silently.
 */
class UpdateRepository(
    private val context: Context,
    private val source: ReleaseSource,
    private val downloader: ApkDownloader,
    val installer: ApkInstaller,
    private val currentVersionCode: Int,
    private val assetName: String,
    private val scope: CoroutineScope,
) {
    private val lastCheckKey = longPreferencesKey("last_check")
    private val snoozedKey = intPreferencesKey("snoozed_version")

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    /** Version the user said "Later" to; the launch prompt stays quiet for it until the next check. */
    private val _snoozedVersion = MutableStateFlow(0)
    val snoozedVersion: StateFlow<Int> = _snoozedVersion.asStateFlow()

    private var job: Job? = null

    /** The launch-time check. Off in screenshot tests, so a real release can't pop a dialog over the UI. */
    var autoCheckEnabled: Boolean = true

    /** Called on app start: checks at most every [CHECK_INTERVAL_MS]. */
    fun checkIfDue() {
        if (!autoCheckEnabled) return
        scope.launch {
            val prefs = context.updateDataStore.data.first()
            _snoozedVersion.value = prefs[snoozedKey] ?: 0
            val last = prefs[lastCheckKey] ?: 0L
            if (System.currentTimeMillis() - last >= CHECK_INTERVAL_MS) checkNow()
        }
    }

    fun checkNow() {
        if (job?.isActive == true) return
        job = scope.launch {
            _state.value = UpdateState.Checking
            _state.value = try {
                val update = UpdatePolicy.evaluate(source.latest(), currentVersionCode, assetName)
                context.updateDataStore.edit { it[lastCheckKey] = System.currentTimeMillis() }
                if (update == null) UpdateState.UpToDate(System.currentTimeMillis()) else UpdateState.Available(update)
            } catch (e: Exception) {
                UpdateState.Failed(e.message ?: "Couldn't reach GitHub")
            }
        }
    }

    fun snooze(update: AvailableUpdate) {
        _snoozedVersion.value = update.versionCode
        scope.launch { context.updateDataStore.edit { it[snoozedKey] = update.versionCode } }
    }

    fun download(update: AvailableUpdate) {
        if (job?.isActive == true) return
        job = scope.launch {
            _state.value = UpdateState.Downloading(update, 0f)
            _state.value = try {
                val apk = downloader.download(update.apkUrl, update.versionCode) { p ->
                    _state.value = UpdateState.Downloading(update, p)
                }
                UpdateState.ReadyToInstall(update, apk)
            } catch (e: Exception) {
                UpdateState.Failed(e.message ?: "Download failed", update)
            }
            (state.value as? UpdateState.ReadyToInstall)?.let { install(it) }
        }
    }

    /** Opens the system installer, or the "Install unknown apps" setting if that isn't allowed yet. */
    fun install(ready: UpdateState.ReadyToInstall) {
        if (installer.canInstall()) installer.install(ready.apk) else installer.openInstallPermissionSettings()
    }

    companion object {
        const val CHECK_INTERVAL_MS = 4 * 60 * 60 * 1000L
    }
}
