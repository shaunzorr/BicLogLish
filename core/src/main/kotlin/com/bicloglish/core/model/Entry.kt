package com.bicloglish.core.model

enum class EntrySource { BUILT_IN, USER }

data class Entry(
    val id: String,
    val english: String,
    val bikol: String,
    val tagalog: String,
    val partOfSpeech: PartOfSpeech = PartOfSpeech.OTHER,
    val categoryKey: String = "",
    val note: String = "",
    /** Bikol usage example and its English translation. */
    val exampleBikol: String = "",
    val exampleEnglish: String = "",
    /** Tagalog usage example and its English translation. */
    val exampleTagalog: String = "",
    val exampleTagalogEnglish: String = "",
    val source: EntrySource = EntrySource.BUILT_IN,
    /** Where a built-in entry came from: blank for hand-curated, "wiktionary" for imported. */
    val origin: String = "",
    /** Root word this entry is formed from (e.g. "kakan" for "magkakan"); blank for root words. */
    val root: String = "",
    /** Archaic, dated, rare or dialectal: ranked lower in search. */
    val isRare: Boolean = false,
    /** Position in the Bikol core vocabulary (1 = learn first); null if not a core word. */
    val coreRank: Int? = null,
    /** Position in the Tagalog core vocabulary (from word frequency); null if not a core word. */
    val tagalogCoreRank: Int? = null,
    /** Short meaning shown on study cards; blank for words outside the study decks. */
    val gloss: String = "",
    /** Tagalog deck word as a card shows it, then other spellings that are also right ("pero / ngunit"). */
    val cardTagalog: String = "",
    /** Marker ("m") or particle ("p"): a grammar word, taught inside sentences rather than by definition. */
    val usage: String = "",
    /** The same for the Bikol word. */
    val usageBikol: String = "",
    /** Decks (by code) that used to teach this word and no longer do. */
    val skippedIn: Set<String> = emptySet(),
) {
    /** "m", "p" or blank for this entry's word in [language]. */
    fun usage(language: Language): String = when (language) {
        Language.TAGALOG -> usage
        Language.BIKOL -> usageBikol
        Language.ENGLISH -> ""
    }

    fun isGrammarWord(language: Language): Boolean = usage(language).isNotEmpty()

    /** What a study card shows for [language]: one clean word, or the short meaning. */
    fun card(language: Language): String = when (language) {
        Language.ENGLISH -> gloss.ifBlank { shorten(english) }
        Language.TAGALOG -> cardTagalog.ifBlank { tagalog }.let { if (cardTagalog.isBlank()) it else it.substringBefore(" / ") }
        Language.BIKOL -> bikol
    }

    /** Everything that counts as right when [language] is typed. */
    fun accepted(language: Language): String = when (language) {
        Language.ENGLISH -> if (gloss.isBlank()) english else "$gloss / $english"
        Language.TAGALOG -> cardTagalog.ifBlank { tagalog }
        Language.BIKOL -> bikol
    }

    /** The language this entry is a headword of: Bikol, or Tagalog for Tagalog-only entries. */
    val primaryLanguage: Language
        get() = if (bikol.isBlank() && tagalog.isNotBlank()) Language.TAGALOG else Language.BIKOL

    val headword: String get() = text(primaryLanguage)

    /** The usage example in [language], or null. English has none of its own. */
    fun example(language: Language): UsageExample? = when (language) {
        Language.BIKOL -> UsageExample.of(Language.BIKOL, exampleBikol, exampleEnglish)
        Language.TAGALOG -> UsageExample.of(Language.TAGALOG, exampleTagalog, exampleTagalogEnglish)
        Language.ENGLISH -> null
    }

    /** Every usage example, the headword language's first. */
    val examples: List<UsageExample>
        get() = listOf(primaryLanguage, Language.BIKOL, Language.TAGALOG).distinct().mapNotNull(::example)

    /** The example to show when studying [languages]: the first of them that has one, else any. */
    fun exampleFor(vararg languages: Language): UsageExample? =
        languages.firstNotNullOfOrNull(::example) ?: examples.firstOrNull()

    fun coreRankFor(language: Language): Int? = when (language) {
        Language.BIKOL -> coreRank
        Language.TAGALOG -> tagalogCoreRank
        Language.ENGLISH -> null
    }

    val isCore: Boolean get() = coreRank != null || tagalogCoreRank != null

    val isFromWiktionary: Boolean get() = origin.equals(ORIGIN_WIKTIONARY, ignoreCase = true)

    val category: Category get() = Categories.forKey(categoryKey)

    val isUserEntry: Boolean get() = source == EntrySource.USER

    fun text(language: Language): String = when (language) {
        Language.ENGLISH -> english
        Language.BIKOL -> bikol
        Language.TAGALOG -> tagalog
    }

    companion object {
        private const val SHORT = 45

        /** The first sense or two of a dictionary definition, short enough to take in at a glance. */
        fun shorten(definition: String): String {
            val parts = definition.split(" / ", ";").map { it.trim() }.filter { it.isNotEmpty() }
            var out = parts.firstOrNull() ?: return definition
            parts.getOrNull(1)?.let { if (out.length + it.length + 2 <= SHORT) out = "$out, $it" }
            return if (out.length <= SHORT) out else out.take(SHORT).substringBeforeLast(' ').trimEnd(',', ' ') + "…"
        }

        const val ORIGIN_WIKTIONARY = "wiktionary"
    }
}
