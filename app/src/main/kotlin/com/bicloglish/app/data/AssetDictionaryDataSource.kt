package com.bicloglish.app.data

import android.content.Context
import com.bicloglish.core.io.TsvDictionaryCodec
import com.bicloglish.core.learn.SentenceBank
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.EntrySource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Loads the bundled dictionary from assets/dictionary.tsv. */
class AssetDictionaryDataSource(private val context: Context) {
    suspend fun load(): List<Entry> = withContext(Dispatchers.IO) {
        val text = context.assets.open(FILE_NAME).bufferedReader().use { it.readText() }
        TsvDictionaryCodec.decode(text, EntrySource.BUILT_IN)
    }

    /** Real sentences for the study words. */
    suspend fun sentences(): SentenceBank = withContext(Dispatchers.IO) {
        SentenceBank.parse(context.assets.open(SENTENCES).bufferedReader().use { it.readText() })
    }

    private companion object {
        const val SENTENCES = "sentences.tsv"
        const val FILE_NAME = "dictionary.tsv"
    }
}
