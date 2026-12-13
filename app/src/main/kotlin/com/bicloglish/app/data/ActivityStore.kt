package com.bicloglish.app.data

import android.content.Context
import com.bicloglish.core.progress.ActivityCodec
import com.bicloglish.core.progress.ActivityLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** Persists cards-answered-per-day (for goals and streaks) as TSV in app-private storage. */
class ActivityStore(context: Context) {
    private val file = File(context.filesDir, "activity.tsv")
    private val mutex = Mutex()

    suspend fun load(): ActivityLog = mutex.withLock {
        withContext(Dispatchers.IO) { if (file.exists()) ActivityCodec.decode(file.readText()) else ActivityLog.EMPTY }
    }

    suspend fun save(log: ActivityLog) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(ActivityCodec.encode(log))
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        }
    }
}
