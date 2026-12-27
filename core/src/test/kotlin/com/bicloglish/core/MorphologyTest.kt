package com.bicloglish.core

import com.bicloglish.core.model.Language
import com.bicloglish.core.morphology.MorphAnalyzer
import com.bicloglish.core.morphology.PieceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MorphologyTest {
    private val tagalogRoots = setOf("kain", "luto", "bili", "inom", "alis", "kina", "matay", "ganda", "ibig", "putol", "ngalan", "kalan", "sama", "aral", "tingin", "hugas", "laki", "sulat")
    private val tl = MorphAnalyzer(Language.TAGALOG) { it in tagalogRoots }

    private fun split(word: String, verb: Boolean? = true): String? =
        tl.analyze(word, isVerb = verb)?.pieces?.joinToString("·") {
            when (it.kind) {
                PieceKind.ROOT -> it.text
                PieceKind.REPEAT -> "{${it.text}}"
                PieceKind.AFFIX -> "[${it.text}]"
            }
        }

    @Test
    fun `tagalog verb aspects split into root and affixes`() {
        assertEquals("k·[um]·ain", split("kumain"))
        assertEquals("{k}·[um]·{a}·kain", split("kumakain"))
        assertEquals("{ka}·kain", split("kakain"))
        assertEquals("k·[in]·ain", split("kinain"))
        assertEquals("{k}·[in]·{a}·kain", split("kinakain"))
        assertEquals("kain·[in]", split("kainin"))
        assertEquals("[nag]·{lu}·luto", split("nagluluto"))
        assertEquals("[mag]·luto", split("magluto"))
        assertEquals("b·[um]·ili", split("bumili"))
        assertEquals("[um]·alis", split("umalis"))
        assertEquals("{a}·alis", split("aalis"))
        assertEquals("[mag]·aral", split("mag-aral"))
        assertNull(tl.analyze("ma-gisa", isVerb = false))
        assertEquals("t·[um]·ingin", split("tumingin"))
        assertEquals("h·[in]·ugas·[an]", split("hinugasan"))
    }

    @Test
    fun `sound changes before suffixes`() {
        assertEquals("inom", tl.analyze("inumin", isVerb = true)?.root)
        assertEquals("bili", tl.analyze("bilhin", isVerb = true)?.root)
    }

    @Test
    fun `nouns and adjectives`() {
        assertEquals("[ma]·ganda", split("maganda", verb = false))
        assertEquals("[ka]·ganda·[han]", split("kagandahan", verb = false))
        assertEquals("[ka]·ibig·[an]", split("kaibigan", verb = false))
        assertEquals("[pag]·kain", split("pagkain", verb = false))
        // pa- + ngalan beats pang- + (k)alan: the longer real root wins.
        assertEquals("ngalan", tl.analyze("pangalan", isVerb = false)?.root)
        // Doubling is only read on verbs: lalaki (man) is not "will grow".
        assertNull(tl.analyze("lalaki", isVerb = false))
        // ma- makes adjectives and verbs, so a noun is not split that way; and ma- beats a doubled "ma".
        assertNull(tl.analyze("makina", isVerb = false, isNoun = true))
        assertEquals("ma", tl.analyze("mamatay", isVerb = true)?.affixes?.single()?.form)
    }

    @Test
    fun `tense explains the verb form`() {
        assertTrue(tl.analyze("kumakain", isVerb = true)!!.tense!!.startsWith("Happening now"))
        assertTrue(tl.analyze("kakain", isVerb = true)!!.tense!!.startsWith("Future"))
        assertTrue(tl.analyze("kinain", isVerb = true)!!.tense!!.startsWith("Finished"))
        assertTrue(tl.analyze("nagluto", isVerb = true)!!.tense!!.startsWith("Finished"))
        assertNull(tl.analyze("maganda", isVerb = false)!!.tense)
    }

    @Test
    fun `unknown roots and short words get no breakdown`() {
        assertNull(tl.analyze("bata"))
        assertNull(tl.analyze("salamat"))
        assertNull(tl.analyze("kain")) // a root itself
        assertNull(tl.analyze("magandang umaga")) // phrase
    }

    @Test
    fun `dictionary root hint explains words whose root is not a headword`() {
        val b = tl.analyze("sumayaw", rootHint = "sayaw<id:dance>", isVerb = true)
        assertNotNull(b)
        assertEquals("sayaw", b!!.root)
    }

    @Test
    fun `bikol uses -on for the object form`() {
        val bcl = MorphAnalyzer(Language.BIKOL) { it in setOf("kakan") }
        assertEquals("kakan", bcl.analyze("kakanon", isVerb = true)?.root)
        assertEquals("-on", bcl.analyze("kakanon", isVerb = true)?.affixes?.last()?.label)
        assertEquals("kakan", bcl.analyze("magkakan", isVerb = true)?.root)
    }
}
