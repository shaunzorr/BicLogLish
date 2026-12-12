package com.bicloglish.app.data

import android.content.Context
import com.bicloglish.core.io.TsvDictionaryCodec
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.EntrySource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** Persists words the user adds, as TSV in app-private storage (same format as the bundled dictionary). */
class UserEntryStore(context: Context) {
    private val file = File(context.filesDir, FILE_NAME)
    private val mutex = Mutex()

    suspend fun load(): List<Entry> = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (!file.exists()) emptyList()
            else TsvDictionaryCodec.decode(file.readText(), EntrySource.USER)
        }
    }

    suspend fun save(entries: List<Entry>) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val tmp = File(file.parentFile, "$FILE_NAME.tmp")
            tmp.writeText(TsvDictionaryCodec.encode(entries))
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        }
    }

    private companion object {
        const val FILE_NAME = "user_entries.tsv"
    }
}
