package com.bicloglish.core.morphology

import com.bicloglish.core.model.Language
import com.bicloglish.core.search.TextNormalizer

/**
 * Splits a Tagalog or Bikol word into root + affixes (prefix, -um- / -in- infix, a doubled first
 * syllable, suffix). A split is only accepted when what is left is a real word of at least [MIN_ROOT] letters:
 * [isKnownRoot] (normalised, no spaces) or the root the dictionary gives for the entry. Words it can't explain get no breakdown, as
 * a wrong breakdown is worse than none.
 */
class MorphAnalyzer(private val language: Language, private val isKnownRoot: (String) -> Boolean) {

    private val prefixes: List<Affix?> = listOf<Affix?>(null) + AffixCatalog.prefixes(language)
    private val suffixes: List<Affix?> = listOf<Affix?>(null) + AffixCatalog.suffixes(language)

    private data class Parse(
        val prefix: Affix?,
        val infix: Affix?,
        val repeat: String?,
        val rootSurface: String,
        val root: String,
        val suffix: Affix?,
        val fromHint: Boolean,
    ) {
        val affixCount: Int get() = listOfNotNull(prefix, infix, repeat, suffix).size
    }

    /**
     * @param rootHint the root the dictionary gives, if any (may be noisy: it is only used when it explains the word)
     * @param isVerb whether the word is a verb; null if unknown. Doubled syllables are only read as tense on verbs.
     * @param isNoun nouns are not read as built with adjective / verb prefixes (makina is a loanword, not ma- + kina).
     */
    fun analyze(word: String, rootHint: String? = null, isVerb: Boolean? = null, isNoun: Boolean = false): Breakdown? {
        val w = clean(word) ?: return null
        if (w.length < 4) return null
        val hint = rootHint?.let(::cleanRoot)?.takeIf { it.length >= 2 && it != w }
        // A hyphen marks the prefix boundary: mag-isa is mag- + isa, never ma- + gisa.
        val hyphenAt = TextNormalizer.normalize(word.trim()).indexOf(' ').takeIf { it > 0 }
        val parses = mutableListOf<Parse>()
        for (prefix in prefixes) {
            val pre = prefix?.form.orEmpty()
            if (!w.startsWith(pre)) continue
            if (hyphenAt != null && pre.length != hyphenAt) continue
            if (isNoun && prefix != null && prefix.form in notOnNouns) continue
            for (suffix in suffixes) {
                val suf = suffix?.form.orEmpty()
                if (pre.length + suf.length >= w.length || !w.endsWith(suf)) continue
                // ka- pairs with -an (kagandahan), never with the object suffixes.
                if (prefix?.form == "ka" && suf in setOf("in", "hin", "on", "hon")) continue
                val middle = w.substring(pre.length, w.length - suf.length)
                stems(middle, prefix, suffix, isVerb).forEach { (infix, repeat, rootSurface) ->
                    rootCandidates(rootSurface, suffix).forEach { root ->
                        val fromHint = root == hint
                        if (root.length >= MIN_ROOT && root != w && (fromHint || isKnownRoot(root))) {
                            parses += Parse(prefix, infix, repeat, rootSurface, root, suffix, fromHint)
                        }
                    }
                }
            }
        }
        val best = parses
            .filter { it.affixCount > 0 }
            .maxWithOrNull(
                compareBy<Parse> { it.fromHint }
                    .thenBy { it.root.length }
                    .thenByDescending { it.affixCount }
                    // Same letters read two ways: a verb's kakain is ka(doubled) + kain, but mamatay is ma- + matay.
                    .thenBy { p ->
                        when {
                            p.repeat != null && p.prefix == null -> 1
                            isVerb == true && p.prefix?.form == "ka" -> 0
                            else -> 2
                        }
                    },
            ) ?: return null
        return Breakdown(
            word = word.trim(),
            root = best.root,
            pieces = pieces(best),
            affixes = listOfNotNull(best.prefix, best.infix, best.repeat?.let { AffixCatalog.repeat.copy(form = it) }, best.suffix),
            tense = if (isVerb == true) tense(best) else null,
        )
    }

    /** Ways [middle] can be infix + doubled syllable + root: (infix, doubled syllable, root as written). */
    private fun stems(middle: String, prefix: Affix?, suffix: Affix?, isVerb: Boolean?): List<Triple<Affix?, String?, String>> {
        val out = mutableListOf<Triple<Affix?, String?, String>>()
        val infixOptions = mutableListOf<Pair<Affix?, String>>(null to middle)
        if (prefix == null) {
            for (infix in AffixCatalog.infixes) {
                if (infix.form == "um" && suffix != null) continue
                if (middle.startsWith(infix.form) && middle.length > infix.form.length + 2 && isVowel(middle[infix.form.length])) {
                    infixOptions += infix to middle.drop(infix.form.length)
                }
                if (middle.length > infix.form.length + 3 && !isVowel(middle[0]) && middle.startsWith(infix.form, 1)) {
                    infixOptions += infix to (middle[0] + middle.drop(1 + infix.form.length))
                }
            }
        }
        for ((infix, base) in infixOptions) {
            out += Triple(infix, null, base)
            if (isVerb == false) continue
            for (k in 1..2) {
                if (base.length <= k + 2) continue
                val root = base.drop(k)
                if (firstSyllable(root) == base.take(k)) out += Triple(infix, base.take(k), root)
            }
        }
        return out
    }

    /** The dictionary forms a root written as [surface] may have. */
    private fun rootCandidates(surface: String, suffix: Affix?): List<String> {
        val out = mutableListOf(surface)
        if (suffix != null) {
            // inom + -in = inumin: a final o becomes u before a suffix.
            val lastU = surface.lastIndexOf('u')
            if (lastU >= surface.length - 2 && lastU > 0) out += surface.substring(0, lastU) + "o" + surface.substring(lastU + 1)
            // bili + -hin = bilhin: the last vowel drops.
            if (suffix.form.startsWith("h") && !isVowel(surface.last())) "aeiou".forEach { out += surface + it }
        }
        return out.distinct()
    }

    private fun pieces(p: Parse): List<Piece> {
        val stem = mutableListOf<Piece>()
        p.repeat?.let { stem += Piece(it, PieceKind.REPEAT) }
        stem += Piece(p.rootSurface, PieceKind.ROOT)
        p.infix?.let { infix ->
            val first = stem.first()
            val infixPiece = Piece(infix.form, PieceKind.AFFIX)
            if (isVowel(first.text[0])) {
                stem.add(0, infixPiece)
            } else {
                stem.removeAt(0)
                stem.addAll(0, listOf(Piece(first.text.take(1), first.kind), infixPiece, Piece(first.text.drop(1), first.kind)))
            }
        }
        return (listOfNotNull(p.prefix?.let { Piece(it.form, PieceKind.AFFIX) }) + stem +
            listOfNotNull(p.suffix?.let { Piece(it.form, PieceKind.AFFIX) })).filter { it.text.isNotEmpty() }
    }

    /** The regular verb forms: aspect (finished / ongoing / future / plain) and focus. */
    private fun tense(p: Parse): String? {
        val doubled = p.repeat != null
        val pre = p.prefix?.form
        val suf = p.suffix?.form
        val objectSuffix = suf in setOf("in", "hin", "on", "hon")
        val placeSuffix = suf in setOf("an", "han")
        return when {
            p.infix?.form == "um" && doubled -> "Happening now: is doing it (doer focus)."
            p.infix?.form == "um" && language == Language.TAGALOG -> "Finished, or the plain form: did it / to do it (doer focus)."
            p.infix?.form == "in" && doubled && placeSuffix -> "Happening now, done to / at someone."
            p.infix?.form == "in" && placeSuffix -> "Finished: was done to / at someone."
            p.infix?.form == "in" && doubled -> "Happening now: is being done (object focus)."
            p.infix?.form == "in" && suf == null -> "Finished: was done (object focus)."
            pre == null && doubled && objectSuffix -> "Future: will be done (object focus)."
            pre == null && doubled && suf == null -> "Future: will do it (doer focus)."
            pre == null && objectSuffix -> "Plain or command form: to be done (object focus)."
            pre == null && placeSuffix -> "Plain or command form, done to / at someone."
            pre in setOf("mag", "ma", "maka", "makapag", "makipag", "magpa", "maki", "mang", "man", "mam") ->
                if (doubled) "Future: will do it." else "Plain or command form: to do it."
            pre in setOf("nag", "na", "naka", "nakapag", "nakipag", "nagpa", "naki", "nang", "nan", "nam") ->
                if (doubled) "Happening now: is doing it." else "Finished: did it."
            pre == "i" -> if (doubled) "Future: will be done with the thing." else "Plain or command form, focus on the thing."
            else -> null
        }
    }

    companion object {
        /** Shorter "roots" (tay, may, hoy...) are almost always false matches. */
        const val MIN_ROOT = 4

        /** Prefixes that make adjectives and verbs: a noun starting with them is usually not built that way. */
        private val notOnNouns = setOf("ma", "na", "mag", "nag", "maka", "naka", "maki", "naki", "pa", "i", "magpa", "nagpa")

        private fun isVowel(c: Char) = c in "aeiou"

        /** The syllable that gets doubled: first consonant + first vowel ("luto" -> "lu", "trabaho" -> "ta", "alis" -> "a"). */
        fun firstSyllable(root: String): String {
            if (root.isEmpty()) return ""
            if (isVowel(root[0])) return root.take(1)
            val vowel = root.firstOrNull(::isVowel) ?: return ""
            return "${root[0]}$vowel"
        }

        /** Normalised single word, hyphens dropped ("mag-aral" -> "magaral"); null for phrases. */
        fun clean(word: String): String? {
            val trimmed = word.trim()
            if (trimmed.isEmpty() || trimmed.contains(' ')) return null
            return TextNormalizer.normalize(trimmed).replace(" ", "").takeIf { it.isNotEmpty() && it.all(Char::isLetter) }
        }

        /** Dictionary roots can carry markup ("bilang<id:count>"); affix-only roots ("ag-") are not roots. */
        fun cleanRoot(root: String): String? {
            val bare = root.substringBefore('<').trim()
            if (bare.isEmpty() || bare.startsWith("-") || bare.endsWith("-")) return null
            return clean(bare)
        }
    }
}
