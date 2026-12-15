package com.bicloglish.core

import com.bicloglish.core.io.TsvDictionaryCodec
import com.bicloglish.core.model.Categories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Guards the shipped data file: every row parses, ids are unique, categories are known. */
class BundledDictionaryTest {
    private val file = File("../app/src/main/assets/dictionary.tsv")

    @Test
    fun `bundled dictionary is well formed`() {
        val text = file.readText()
        val dataRows = text.lines().drop(1).count { it.isNotBlank() && !it.startsWith("#") }
        val entries = TsvDictionaryCodec.decode(text)

        assertEquals("rows missing english or a headword", dataRows, entries.size)
        assertTrue(entries.size >= 300)
        assertEquals(entries.size, entries.map { it.id }.toSet().size)
        val known = Categories.all.map { it.key }.toSet()
        val unknown = entries.filter { it.categoryKey !in known }.map { it.english }
        assertTrue("unknown categories: $unknown", unknown.isEmpty())
    }
}
