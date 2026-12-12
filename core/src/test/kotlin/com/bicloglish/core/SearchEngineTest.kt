package com.bicloglish.core

import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.search.SearchEngine
import com.bicloglish.core.search.TextNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchEngineTest {
    private val entries = listOf(
        Entry("1", "dog", "ayam", "aso"),
        Entry("2", "good morning", "marhay na aga", "magandang umaga"),
        Entry("3", "good", "marhay", "mabuti / maganda"),
        Entry("4", "road", "dalan", "daan"),
        Entry("5", "old (thing)", "daan", "luma"),
    )
    private val engine = SearchEngine(entries)

    @Test
    fun `exact match ranks above prefix match`() {
        val results = engine.search("marhay")
        assertEquals("3", results.first().entry.id)
        assertEquals(Language.BIKOL, results.first().matchedLanguage)
        assertEquals("2", results[1].entry.id)
    }

    @Test
    fun `searches tagalog variants split by slash`() {
        assertEquals("3", engine.search("maganda").first().entry.id)
    }

    @Test
    fun `language filter limits matches`() {
        // "daan" is Tagalog for road and Bikol for old
        assertEquals(setOf("4", "5"), engine.search("daan").map { it.entry.id }.toSet())
        assertEquals(listOf("5"), engine.search("daan", setOf(Language.BIKOL)).map { it.entry.id })
    }

    @Test
    fun `ignores case accents and punctuation`() {
        assertEquals("1", engine.search("  ÁYAM! ").first().entry.id)
        assertEquals("ano an boot", TextNormalizer.normalize("Anó an boot?"))
    }

    @Test
    fun `parenthetical text is searchable separately`() {
        assertEquals("5", engine.search("old").first().entry.id)
        assertTrue(engine.search("thing").any { it.entry.id == "5" })
    }

    @Test
    fun `blank query returns nothing`() {
        assertTrue(engine.search("   ").isEmpty())
    }
}
