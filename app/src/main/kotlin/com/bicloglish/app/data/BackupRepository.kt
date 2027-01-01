package com.bicloglish.app.data

import android.content.Context
import com.bicloglish.app.game.GameRepository
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bicloglish.core.backup.BackupCodec
import com.bicloglish.core.backup.BackupData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val Context.backupDataStore by preferencesDataStore(name = "backup")

data class BackupStatus(
    val linkedUri: String? = null,
    val fileName: String? = null,
    val lastBackupMillis: Long? = null,
    val lastError: String? = null,
) {
    val isLinked: Boolean get() = linkedUri != null
}

data class RestoreSummary(val favorites: Int, val userWords: Int, val reviewedCards: Int)

/**
 * Backs up personal data (saved words, own words, review progress) to a file the user picks with the
 * system file picker, typically on Google Drive. Once linked, every change is written to that file
 * automatically, so another phone can restore from it.
 */
class BackupRepository(
    private val context: Context,
    private val dictionary: DictionaryRepository,
    private val study: StudyRepository,
    private val game: GameRepository,
    private val hooks: MemoryHookRepository,
    private val confusions: ConfusionRepository,
    scope: CoroutineScope,
) {
    private val writeMutex = Mutex()
    private val resolver get() = context.contentResolver

    val status: Flow<BackupStatus> = context.backupDataStore.data.map { p ->
        BackupStatus(p[URI], p[NAME], p[LAST_BACKUP], p[LAST_ERROR])
    }

    /** Current personal data, or null while anything is still loading. */
    private val currentData: Flow<BackupData?> = combine(
        combine(dictionary.snapshot, dictionary.favoriteIds, study.states, study.activity, game.profile) { snapshot, favorites, states, activity, profile ->
            if (!snapshot.isLoaded || states == null || activity == null || profile == null) null
            else BackupData(favorites, snapshot.entries.filter { it.isUserEntry }, states, activity, profile)
        },
        hooks.hooks,
        confusions.pairs,
        study.choices,
    ) { data, hookMap, pairs, choices ->
        if (data == null || hookMap == null || pairs == null || choices == null) null
        else data.copy(hooks = hookMap, confusions = pairs, choices = choices)
    }

    // Must come after every property autoBackup() reads: the collector starts on another thread at
    // once, and reading a property the constructor hasn't assigned yet crashed the app at launch.
    init {
        scope.launch { autoBackup() }
    }

    @OptIn(FlowPreview::class)
    private suspend fun autoBackup() {
        currentData.filterNotNull()
            .distinctUntilChanged()
            .drop(1) // the first value is just what was loaded from disk
            .debounce(AUTO_BACKUP_DELAY_MS)
            .collect { data -> if (status.first().isLinked) write(data) }
    }

    /** Links [uri] (from ACTION_CREATE_DOCUMENT / OPEN_DOCUMENT) and writes a backup to it. */
    suspend fun link(uri: Uri): Result<Unit> = runCatching {
        resolver.takePersistableUriPermission(
            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        context.backupDataStore.edit { p ->
            p[URI] = uri.toString()
            p[NAME] = displayName(uri) ?: "backup file"
            p.remove(LAST_ERROR)
        }
    }.mapCatching { backupNow().getOrThrow() }

    suspend fun unlink() {
        val uri = status.first().linkedUri?.let(Uri::parse)
        if (uri != null) {
            runCatching {
                resolver.releasePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
        context.backupDataStore.edit { it.clear() }
    }

    suspend fun backupNow(): Result<Unit> {
        val data = currentData.filterNotNull().first()
        return write(data)
    }

    /** Reads a backup file and merges it into this phone's data. Nothing local is deleted. */
    suspend fun restore(uri: Uri): Result<RestoreSummary> = runCatching {
        val text = withContext(Dispatchers.IO) {
            resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Could not open the file")
        }
        val incoming = BackupCodec.decode(text)
        val local = currentData.filterNotNull().first()
        val merged = local.mergedWith(incoming)
        dictionary.replacePersonalData(merged.favoriteIds, merged.userEntries)
        study.replaceAll(merged.reviews, merged.activity)
        merged.game?.let { game.replace(it) }
        hooks.replaceAll(merged.hooks)
        confusions.replaceAll(merged.confusions)
        study.replaceChoices { merged.choices }
        RestoreSummary(incoming.favoriteIds.size, incoming.userEntries.size, incoming.reviews.size)
    }

    private suspend fun write(data: BackupData): Result<Unit> = writeMutex.withLock {
        val uri = status.first().linkedUri?.let(Uri::parse)
            ?: return Result.failure(IllegalStateException("No backup file linked"))
        val result = runCatching {
            withContext(Dispatchers.IO) {
                val stream = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull()
                    ?: resolver.openOutputStream(uri, "w")
                    ?: error("Could not open the backup file for writing")
                stream.bufferedWriter().use { it.write(BackupCodec.encode(data)) }
            }
        }
        context.backupDataStore.edit { p ->
            result.onSuccess {
                p[LAST_BACKUP] = System.currentTimeMillis()
                p.remove(LAST_ERROR)
            }.onFailure { p[LAST_ERROR] = it.message ?: it.javaClass.simpleName }
        }
        result
    }

    private fun displayName(uri: Uri): String? = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private companion object {
        const val AUTO_BACKUP_DELAY_MS = 3_000L
        val URI = stringPreferencesKey("uri")
        val NAME = stringPreferencesKey("name")
        val LAST_BACKUP = longPreferencesKey("last_backup")
        val LAST_ERROR = stringPreferencesKey("last_error")
    }
}
