package com.bicloglish.app.data

import android.content.Context
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.MemoryHookCodec
import com.bicloglish.core.study.ReviewState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** Your memory hooks, one per word per language, stored as TSV in app-private storage. */
class MemoryHookRepository(context: Context, scope: CoroutineScope) {
    private val file = File(context.filesDir, FILE_NAME)
    private val mutex = Mutex()
    private val _hooks = MutableStateFlow<Map<String, String>?>(null)

    /** Hooks keyed like review states ("tl:entryId"); null until loaded. */
    val hooks: StateFlow<Map<String, String>?> = _hooks.asStateFlow()

    init {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching { if (file.exists()) MemoryHookCodec.decode(file.readText()) else emptyMap() }.getOrDefault(emptyMap())
            }
            _hooks.value = loaded
        }
    }

    /** Saves [hook] for the word in [deck]; a blank hook removes it. */
    suspend fun set(deck: Deck, entryId: String, hook: String) = mutex.withLock {
        val key = ReviewState.keyOf(deck, entryId)
        val clean = MemoryHookCodec.clean(hook)
        val current = loaded()
        save(if (clean.isEmpty()) current - key else current + (key to clean))
    }

    suspend fun replaceAll(hooks: Map<String, String>) = mutex.withLock { save(hooks) }

    private suspend fun loaded(): Map<String, String> = _hooks.value ?: emptyMap()

    private suspend fun save(next: Map<String, String>) {
        _hooks.value = next
        withContext(Dispatchers.IO) {
            val tmp = File(file.parentFile, "$FILE_NAME.tmp")
            tmp.writeText(MemoryHookCodec.encode(next))
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        }
    }

    private companion object {
        const val FILE_NAME = "memory_hooks.tsv"
    }
}
