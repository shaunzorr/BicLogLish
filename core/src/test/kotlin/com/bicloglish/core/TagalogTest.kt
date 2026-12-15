package com.bicloglish.core

import com.bicloglish.core.family.WordFamilies
import com.bicloglish.core.io.TsvDictionaryCodec
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.EntrySource
import com.bicloglish.core.model.Language
import com.bicloglish.core.search.SearchEngine
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.NewCardPicker
import com.bicloglish.core.study.NewCardSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TagalogTest {

    private val bundled: List<Entry> by lazy {
        val file = listOf("../app/src/main/assets/dictionary.tsv", "app/src/main/assets/dictionary.tsv").map(::File).first { it.exists() }
        TsvDictionaryCodec.decode(file.readText(), EntrySource.BUILT_IN)
    }

    @Test fun bundledDictionaryHasTagalogEntriesAndCore() {
        val tagalogOnly = bundled.filter { it.primaryLanguage == Language.TAGALOG }
        assertTrue("expected Tagalog-only entries, got ${tagalogOnly.size}", tagalogOnly.size > 10_000)
        assertTrue(tagalogOnly.all { it.id.startsWith("b-tl-") })
        assertEquals("ids must be unique", bundled.size, bundled.map { it.id }.toSet().size)

        val ranks = bundled.mapNotNull { it.tagalogCoreRank }
        assertTrue("expected a Tagalog core list, got ${ranks.size}", ranks.size >= 1000)
        assertEquals(ranks.size, ranks.toSet().size)
        assertEquals("ang", bundled.first { it.tagalogCoreRank == 1 }.tagalog)
        assertEquals("for", bundled.first { it.tagalog == "para" && it.tagalogCoreRank != null }.english)
    }

    @Test fun tagalogDeckUsesTagalogRanks() {
        val entries = listOf(
            Entry(id = "x", english = "x", bikol = "x", tagalog = "x", coreRank = 1, tagalogCoreRank = 2),
            Entry(id = "y", english = "y", bikol = "", tagalog = "y", tagalogCoreRank = 1),
            Entry(id = "z", english = "z", bikol = "z", tagalog = "z", coreRank = 2),
        )
        assertEquals(listOf("y", "x"), NewCardPicker.candidates(entries, emptySet(), NewCardSource.CORE, Deck.TAGALOG) { true }.map { it.id })
        assertEquals(listOf("x", "z"), NewCardPicker.candidates(entries, emptySet(), NewCardSource.CORE, Deck.BIKOL) { true }.map { it.id })
    }

    @Test fun tagalogOnlyEntriesUseTagalogAsHeadword() {
        val decoded = TsvDictionaryCodec.decode("english\tbikol\ttagalog\tcore_tl\nhouse\t\tbahay\t7\n")
        val entry = decoded.single()
        assertEquals(Language.TAGALOG, entry.primaryLanguage)
        assertEquals("bahay", entry.headword)
        assertEquals("b-tl-bahay-house", entry.id)
        assertEquals(7, TsvDictionaryCodec.decode(TsvDictionaryCodec.encode(decoded)).single().tagalogCoreRank)
    }

    @Test fun familiesDoNotMixLanguages() {
        val bikolRoot = Entry(id = "1", english = "eat", bikol = "kakan", tagalog = "")
        val tagalogSame = Entry(id = "2", english = "x", bikol = "", tagalog = "kakan")
        assertTrue(WordFamilies(listOf(bikolRoot, tagalogSame)).familyOf(bikolRoot).isEmpty())
    }

    @Test fun commonWordsRankFirstInSearch() {
        val top = SearchEngine(bundled).search("bahay", setOf(Language.TAGALOG)).first()
        assertTrue("got ${top.entry.english}", top.entry.english.contains("house"))
    }
}
