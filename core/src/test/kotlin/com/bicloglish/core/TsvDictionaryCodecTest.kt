package com.bicloglish.core

import com.bicloglish.core.io.TsvDictionaryCodec
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.EntrySource
import com.bicloglish.core.model.PartOfSpeech
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TsvDictionaryCodecTest {

    @Test
    fun `decodes rows by header name and skips comments and incomplete rows`() {
        val tsv = """
            # comment
            bikol	english	tagalog	pos	category
            ayam	dog	aso	noun	animals
            	no headword		noun	animals
            		bahay	noun	home
            ikos	cat	pusa	noun	animals
        """.trimIndent()

        val entries = TsvDictionaryCodec.decode(tsv)

        assertEquals(2, entries.size)
        assertEquals("dog", entries[0].english)
        assertEquals("ayam", entries[0].bikol)
        assertEquals(PartOfSpeech.NOUN, entries[0].partOfSpeech)
        assertEquals("b-ayam-dog", entries[0].id)
    }

    @Test
    fun `duplicate rows get unique ids`() {
        val tsv = "english\tbikol\ndog\tayam\ndog\tayam\n"
        val ids = TsvDictionaryCodec.decode(tsv).map { it.id }
        assertEquals(listOf("b-ayam-dog", "b-ayam-dog-2"), ids)
    }

    @Test
    fun `encode then decode round-trips user entries and strips tabs`() {
        val original = listOf(
            Entry("u-1", "river", "salog", "ilog", PartOfSpeech.NOUN, "nature", "has\ttab", source = EntrySource.USER)
        )
        val decoded = TsvDictionaryCodec.decode(TsvDictionaryCodec.encode(original), EntrySource.USER)
        assertEquals(1, decoded.size)
        assertEquals("u-1", decoded[0].id)
        assertEquals("has tab", decoded[0].note)
        assertTrue(decoded[0].isUserEntry)
    }
}
