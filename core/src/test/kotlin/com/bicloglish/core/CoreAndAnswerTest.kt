package com.bicloglish.core

import com.bicloglish.core.io.TsvDictionaryCodec
import com.bicloglish.core.learn.AnswerChecker
import com.bicloglish.core.learn.AnswerVerdict
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.EntrySource
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.NewCardPicker
import com.bicloglish.core.study.NewCardSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CoreAndAnswerTest {

    private fun verdict(typed: String, answer: String) = AnswerChecker.check(typed, answer).verdict

    @Test fun acceptsAnyVariantIgnoringCaseAccentsAndHyphens() {
        assertEquals(AnswerVerdict.CORRECT, verdict("ka", "Ika / Ka"))
        assertEquals(AnswerVerdict.CORRECT, verdict("IKA", "Ika / Ka"))
        assertEquals(AnswerVerdict.CORRECT, verdict("magkakan", "magkakán"))
        assertEquals(AnswerVerdict.CORRECT, verdict("mag kakan", "mag-kakán"))
        assertEquals(AnswerVerdict.CORRECT, verdict("eat", "to eat; to consume"))
        assertEquals(AnswerVerdict.CORRECT, verdict("to consume", "to eat; to consume"))
        assertEquals(AnswerVerdict.CORRECT, verdict("we", "we (including you)"))
    }

    @Test fun smallTyposAreCloseOthersWrong() {
        assertEquals(AnswerVerdict.CLOSE, verdict("marhai", "Marhay"))
        assertEquals(AnswerVerdict.CLOSE, verdict("magayun", "magayon"))
        assertEquals(AnswerVerdict.WRONG, verdict("ka", "Kami"))
        assertEquals(AnswerVerdict.WRONG, verdict("iyo", "Dai"))
        assertEquals(AnswerVerdict.WRONG, verdict("", "Dai"))
        assertEquals(AnswerVerdict.WRONG, verdict("sa", "si")) // short words get no typo allowance
    }

    @Test fun coreSourceOrdersByRankThenSavedWords() {
        fun e(id: String, rank: Int? = null, origin: String = "wiktionary") =
            Entry(id = id, english = id, bikol = id, tagalog = id, origin = origin, coreRank = rank)
        val entries = listOf(e("c3", 3), e("x"), e("c1", 1), e("fav"), e("c2", 2), e("mine").copy(source = EntrySource.USER))
        val picked = NewCardPicker.candidates(entries, setOf("fav", "c2"), NewCardSource.CORE, Deck.BIKOL) { true }
        assertEquals(listOf("c1", "c2", "c3", "fav", "mine"), picked.map { it.id })
    }

    @Test fun bundledDictionaryHasRankedCoreWords() {
        val file = listOf("../app/src/main/assets/dictionary.tsv", "app/src/main/assets/dictionary.tsv").map(::File).first { it.exists() }
        val entries = TsvDictionaryCodec.decode(file.readText(), EntrySource.BUILT_IN)
        val ranks = entries.mapNotNull { it.coreRank }
        assertTrue("expected a core list, got ${ranks.size}", ranks.size >= 400)
        assertEquals("ranks must be unique", ranks.size, ranks.toSet().size)
        assertEquals("Iyo", entries.first { it.coreRank == 1 }.bikol)
    }
}
