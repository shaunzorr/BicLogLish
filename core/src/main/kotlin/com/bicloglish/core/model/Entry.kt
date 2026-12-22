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
) {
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
        const val ORIGIN_WIKTIONARY = "wiktionary"
    }
}
