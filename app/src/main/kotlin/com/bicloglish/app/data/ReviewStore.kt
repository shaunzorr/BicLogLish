package com.bicloglish.app.data

import android.content.Context
import com.bicloglish.core.study.ReviewState
import com.bicloglish.core.study.ReviewStateCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** Persists spaced-repetition state as TSV in app-private storage. */
class ReviewStore(context: Context) {
    private val file = File(context.filesDir, "reviews.tsv")
    private val mutex = Mutex()

    suspend fun load(): Map<String, ReviewState> = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (file.exists()) ReviewStateCodec.decode(file.readText()) else emptyMap()
        }
    }

    suspend fun save(states: Map<String, ReviewState>) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(ReviewStateCodec.encode(states.values))
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        }
    }
}
