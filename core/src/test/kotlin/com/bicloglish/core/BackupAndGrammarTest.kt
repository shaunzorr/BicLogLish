package com.bicloglish.core

import com.bicloglish.core.backup.BackupCodec
import com.bicloglish.core.backup.BackupData
import com.bicloglish.core.family.WordFamilies
import com.bicloglish.core.grammar.GrammarBlock
import com.bicloglish.core.grammar.GrammarParser
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.EntrySource
import com.bicloglish.core.search.SearchEngine
import com.bicloglish.core.progress.ActivityLog
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.Grade
import com.bicloglish.core.study.SrsScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BackupAndGrammarTest {

    @Test
    fun `backup round-trips and merges`() {
        val word = Entry("u-1", "river", "salog", "ilog", source = EntrySource.USER)
        val old = SrsScheduler.review(null, "b-x", Grade.GOOD, 100)
        val newer = SrsScheduler.review(old, "b-x", Grade.GOOD, 105)
        val activity = ActivityLog.EMPTY.plus(Deck.BIKOL, 105, 12).plus(Deck.TAGALOG, 105, 3)
        val data = BackupData(setOf("b-x", "u-1"), listOf(word), mapOf(newer.key to newer), activity)

        val decoded = BackupCodec.decode(BackupCodec.encode(data))
        assertEquals(data, decoded)

        val local = BackupData(setOf("b-y"), emptyList(), mapOf(old.key to old), ActivityLog.EMPTY.plus(Deck.BIKOL, 105, 20))
        val merged = local.mergedWith(decoded)
        assertEquals(setOf("b-x", "b-y", "u-1"), merged.favoriteIds)
        assertEquals(newer, merged.reviews[newer.key])
        assertEquals(20, merged.activity.count(Deck.BIKOL, 105))
        assertEquals(3, merged.activity.count(Deck.TAGALOG, 105))
        assertEquals(1, merged.userEntries.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects files that are not backups`() {
        BackupCodec.decode("hello")
    }

    @Test
    fun `word families group forms and rank roots first`() {
        val root = Entry("1", "eat", "kakán", "")
        val form = Entry("2", "to eat", "magkakán", "", root = "kakan")
        val other = Entry("3", "food", "kakanon", "", root = "kakan")
        val families = WordFamilies(listOf(form, other, root))
        assertEquals(listOf("3", "2"), families.familyOf(root).map { it.id }) // alphabetical: kakanon, magkakán
        assertEquals("1", families.familyOf(form).first().id)
        assertTrue(families.isRedundantDerived(form))
        assertFalse(families.isRedundantDerived(root))

        // root outranks the derived form for the same English match
        val results = SearchEngine(listOf(form, root)).search("eat")
        assertEquals("1", results.first().entry.id)
    }

    @Test
    fun `grammar parser builds blocks`() {
        val lessons = GrammarParser.parse(
            """
            # markers | Markers | How nouns are marked
            ## Common nouns
            Bikol marks nouns
            with small words.
            - an: the subject
            > Magayon an bukid. | The mountain is beautiful. | Maganda ang bundok.
            | Role | Common | Personal |
            | subject | an | si |
            // comment
            # second | Second |
            """.trimIndent()
        )
        assertEquals(2, lessons.size)
        val b = lessons[0].blocks
        assertEquals(GrammarBlock.Heading("Common nouns"), b[0])
        assertEquals(GrammarBlock.Paragraph("Bikol marks nouns with small words."), b[1])
        assertEquals(GrammarBlock.Bullet("an: the subject"), b[2])
        assertEquals("Maganda ang bundok.", (b[3] as GrammarBlock.Example).tagalog)
        assertEquals(2, (b[4] as GrammarBlock.Table).rows.size)
        assertEquals(5, b.size)
    }

    @Test
    fun `bundled grammar guide parses`() {
        val lessons = GrammarParser.parse(File("../app/src/main/assets/grammar.txt").readText())
        assertTrue(lessons.size >= 8)
        assertEquals(lessons.size, lessons.map { it.id }.toSet().size)
        lessons.forEach { assertTrue("${it.id} is empty", it.blocks.isNotEmpty()) }
    }
}
