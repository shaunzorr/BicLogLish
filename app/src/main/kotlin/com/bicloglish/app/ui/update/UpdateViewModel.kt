package com.bicloglish.app.ui.update

import androidx.lifecycle.ViewModel
import com.bicloglish.app.BuildConfig
import com.bicloglish.app.update.UpdateRepository
import com.bicloglish.app.update.UpdateState
import com.bicloglish.core.update.AvailableUpdate
import kotlinx.coroutines.flow.StateFlow

class UpdateViewModel(private val repository: UpdateRepository) : ViewModel() {
    val state: StateFlow<UpdateState> = repository.state
    val snoozedVersion: StateFlow<Int> = repository.snoozedVersion
    val currentVersion: String = BuildConfig.VERSION_NAME

    fun checkIfDue() = repository.checkIfDue()
    fun checkNow() = repository.checkNow()
    fun download(update: AvailableUpdate) = repository.download(update)
    fun install(ready: UpdateState.ReadyToInstall) = repository.install(ready)
    fun later(update: AvailableUpdate) = repository.snooze(update)
}

/** The update a state refers to, if any. */
val UpdateState.update: AvailableUpdate?
    get() = when (this) {
        is UpdateState.Available -> update
        is UpdateState.Downloading -> update
        is UpdateState.ReadyToInstall -> update
        is UpdateState.Failed -> update
        else -> null
    }
