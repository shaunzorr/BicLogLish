package com.bicloglish.app.data

import android.content.Context
import com.bicloglish.core.grammar.GrammarLesson
import com.bicloglish.core.grammar.GrammarParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Grammar guide lessons from assets/grammar.txt, parsed once. */
class GrammarRepository(private val context: Context) {
    private val mutex = Mutex()
    private var cache: List<GrammarLesson>? = null

    suspend fun lessons(): List<GrammarLesson> = mutex.withLock {
        cache ?: withContext(Dispatchers.IO) {
            GrammarParser.parse(context.assets.open("grammar.txt").bufferedReader().use { it.readText() })
        }.also { cache = it }
    }

    suspend fun lesson(id: String): GrammarLesson? = lessons().firstOrNull { it.id == id }
}
