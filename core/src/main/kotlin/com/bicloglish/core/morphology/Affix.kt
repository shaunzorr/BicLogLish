package com.bicloglish.core.morphology

import com.bicloglish.core.model.Language

enum class AffixPosition { PREFIX, INFIX, SUFFIX, REPEAT }

/**
 * A word-building piece such as "mag-", "-um-" or "-an", with a plain-English meaning.
 * [label] is how it is written for a learner: "mag-", "-um-", "-an".
 */
data class Affix(val form: String, val position: AffixPosition, val meaning: String) {
    val label: String
        get() = when (position) {
            AffixPosition.PREFIX -> "$form-"
            AffixPosition.INFIX -> "-$form-"
            AffixPosition.SUFFIX -> "-$form"
            AffixPosition.REPEAT -> "$form (repeated)"
        }
}

/** The affixes the analyser knows, per language. Meanings are short and learner-oriented. */
object AffixCatalog {
    private fun p(form: String, meaning: String) = Affix(form, AffixPosition.PREFIX, meaning)
    private fun s(form: String, meaning: String) = Affix(form, AffixPosition.SUFFIX, meaning)

    private const val ACTOR = "the doer is the focus: does it"
    private const val OBJECT_DONE = "done to something, and finished"
    private const val PLACE = "a place for it, or done to / at / for someone"
    private const val THING = "done to the thing (object focus)"

    private val shared = listOf(
        p("nakapag", "managed to do it (finished)"),
        p("makapag", "able to do it"),
        p("nakipag", "did it together with someone"),
        p("makipag", "do it together with someone"),
        p("magpa", "have someone do it (for you)"),
        p("nagpa", "had someone do it (finished)"),
        p("naka", "managed to (finished), or in a position / state"),
        p("maka", "able to, manage to"),
        p("naki", "joined in, asked to share (finished)"),
        p("maki", "join in, ask to share"),
        p("taga", "the one whose job it is, or someone from"),
        p("mag", "$ACTOR (deliberate or repeated action)"),
        p("nag", "did it: the finished form of mag-"),
        p("pag", "the act of doing it (-ing)"),
        p("mang", "do it habitually or as a job"),
        p("man", "do it habitually or as a job"),
        p("mam", "do it habitually or as a job"),
        p("nang", "did it habitually (finished mang-)"),
        p("nan", "did it habitually (finished mang-)"),
        p("nam", "did it habitually (finished mang-)"),
        p("pang", "used for it, or for the purpose of"),
        p("pan", "used for it, or for the purpose of"),
        p("pam", "used for it, or for the purpose of"),
        p("ka", "fellow / companion; with -an, the quality itself"),
        p("ma", "describes a quality (adjective), or to become / happen"),
        p("na", "became / happened: the finished form of ma-"),
        p("pa", "make or let someone do it"),
        p("i", "$THING: put, give or do something"),
    )

    private val tagalogOnly = listOf(
        p("ipinag", "was done for someone (finished ipag-)"),
        p("ipina", "was had done (finished ipa-)"),
        p("ipag", "do it for someone, or with something"),
        p("ipa", "have something done"),
        p("pinag", "was done (finished pag- verb, object focus)"),
        p("ika", "makes an ordinal: -th (ikalawa = second)"),
    )

    private val bikolOnly = listOf(
        p("para", "someone who habitually does or is it"),
    )

    val infixes = listOf(
        Affix("um", AffixPosition.INFIX, ACTOR),
        Affix("in", AffixPosition.INFIX, OBJECT_DONE),
    )

    val repeat = Affix("", AffixPosition.REPEAT, "the first syllable doubled: not finished yet (happening now or will happen)")

    private val tagalogSuffixes = listOf(
        s("hin", THING), s("in", THING), s("han", PLACE), s("an", PLACE),
    )

    private val bikolSuffixes = listOf(
        s("hon", "$THING, like Tagalog -in"), s("on", "$THING, like Tagalog -in"), s("han", PLACE), s("an", PLACE),
    )

    /** Longest first, so "nakapag-" is tried before "naka-" and "na-". */
    fun prefixes(language: Language): List<Affix> = when (language) {
        Language.TAGALOG -> shared + tagalogOnly
        Language.BIKOL -> shared + bikolOnly
        Language.ENGLISH -> emptyList()
    }.sortedByDescending { it.form.length }

    fun suffixes(language: Language): List<Affix> = when (language) {
        Language.TAGALOG -> tagalogSuffixes
        Language.BIKOL -> bikolSuffixes
        Language.ENGLISH -> emptyList()
    }

    /** The full set, for the grammar guide. */
    fun all(language: Language): List<Affix> = prefixes(language) + infixes + suffixes(language) + repeat
}
