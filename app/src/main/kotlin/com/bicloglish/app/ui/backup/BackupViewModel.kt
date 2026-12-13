package com.bicloglish.app.ui.backup

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bicloglish.app.data.BackupRepository
import com.bicloglish.app.data.BackupStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BackupViewModel(private val repository: BackupRepository) : ViewModel() {
    val status: StateFlow<BackupStatus> =
        repository.status.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BackupStatus())

    private val _message = MutableStateFlow<String?>(null)
    /** One-off result message shown to the user. */
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    fun link(uri: Uri) = run("Backup file linked. Changes are now saved there automatically.") {
        repository.link(uri).getOrThrow()
    }

    fun backupNow() = run("Backed up.") { repository.backupNow().getOrThrow() }

    fun unlink() = run("Backup file unlinked. Nothing was deleted.") { repository.unlink() }

    fun restore(uri: Uri, keepSyncing: Boolean) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.restore(uri)
            _message.value = result.fold(
                onSuccess = { s ->
                    var text = "Restored ${s.favorites} saved words, ${s.userWords} of your own words and " +
                        "${s.reviewedCards} cards of review progress."
                    if (keepSyncing) {
                        repository.link(uri).onFailure {
                            text += " Couldn't keep backing up to that file (${it.message}); link a new backup file instead."
                        }
                    }
                    text
                },
                onFailure = { "Restore failed: ${it.message}" },
            )
            _busy.value = false
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    private fun run(success: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            _message.value = runCatching { block() }.fold({ success }, { "Failed: ${it.message}" })
            _busy.value = false
        }
    }
}
