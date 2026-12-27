package com.bicloglish.app.data

import android.content.Context
import com.bicloglish.core.confusion.ConfusedPair
import com.bicloglish.core.confusion.ConfusionCodec
import com.bicloglish.core.confusion.ConfusionLog
import com.bicloglish.core.study.Deck
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** Word pairs you mix up, stored as TSV in app-private storage. */
class ConfusionRepository(context: Context, scope: CoroutineScope) {
    private val file = File(context.filesDir, FILE_NAME)
    private val mutex = Mutex()
    private val _pairs = MutableStateFlow<Map<String, ConfusedPair>?>(null)

    /** Pairs keyed by [ConfusedPair.key]; null until loaded. */
    val pairs: StateFlow<Map<String, ConfusedPair>?> = _pairs.asStateFlow()

    init {
        scope.launch {
            _pairs.value = withContext(Dispatchers.IO) {
                runCatching { if (file.exists()) ConfusionCodec.decode(file.readText()) else emptyMap() }.getOrDefault(emptyMap())
            }
        }
    }

    suspend fun record(deck: Deck, targetId: String, typedId: String, day: Long) =
        update { ConfusionLog.record(it, deck, targetId, typedId, day) }

    suspend fun drilled(key: String, score: Int, total: Int, day: Long) = update { ConfusionLog.drilled(it, key, score, total, day) }

    suspend fun remove(key: String) = update { it - key }

    suspend fun replaceAll(pairs: Map<String, ConfusedPair>) = update { pairs }

    private suspend fun update(transform: (Map<String, ConfusedPair>) -> Map<String, ConfusedPair>) = mutex.withLock {
        val next = transform(pairs.first { it != null }!!)
        _pairs.value = next
        withContext(Dispatchers.IO) {
            val tmp = File(file.parentFile, "$FILE_NAME.tmp")
            tmp.writeText(ConfusionCodec.encode(next))
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        }
    }

    private companion object {
        const val FILE_NAME = "confused_pairs.tsv"
    }
}
