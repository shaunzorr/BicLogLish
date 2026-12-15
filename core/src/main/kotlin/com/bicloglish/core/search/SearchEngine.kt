package com.bicloglish.core.search

import com.bicloglish.core.family.WordFamilies
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language

data class SearchResult(
    val entry: Entry,
    val matchedLanguage: Language,
    val score: Int,
)

/**
 * In-memory ranked search across all three languages.
 * Index is built once per entry list; queries are cheap for dictionaries of a few thousand entries.
 */
class SearchEngine(entries: List<Entry>) {

    /** A normalised variant and its words, split once here rather than on every keystroke. */
    private class Variant(val text: String) {
        val words: List<String> = text.split(' ')
    }

    private class IndexedEntry(val entry: Entry, val variants: Map<Language, List<Variant>>)

    private val index: List<IndexedEntry> = entries.map { entry ->
        IndexedEntry(entry, Language.entries.associateWith { language -> TextNormalizer.variants(entry.text(language)).map(::Variant) })
    }

    val size: Int get() = index.size

    fun search(
        query: String,
        languages: Set<Language> = Language.entries.toSet(),
        limit: Int = 200,
    ): List<SearchResult> {
        val q = TextNormalizer.normalize(query)
        if (q.isEmpty() || languages.isEmpty()) return emptyList()
        val queryTokens = q.split(' ')

        return index.asSequence()
            .mapNotNull { indexed -> bestMatch(indexed, q, queryTokens, languages) }
            .sortedWith(
                compareByDescending<SearchResult> { it.score }
                    .thenBy { it.entry.text(it.matchedLanguage).length }
                    .thenBy { it.entry.text(it.matchedLanguage).lowercase() }
            )
            .take(limit)
            .toList()
    }

    private fun bestMatch(
        indexed: IndexedEntry,
        q: String,
        queryTokens: List<String>,
        languages: Set<Language>,
    ): SearchResult? {
        var best: SearchResult? = null
        for (language in Language.entries) {
            if (language !in languages) continue
            val score = indexed.variants[language].orEmpty().maxOfOrNull { score(it, q, queryTokens) } ?: 0
            if (score > 0 && (best == null || score > best.score)) {
                best = SearchResult(indexed.entry, language, score - penalty(indexed.entry) + bonus(indexed.entry, language))
            }
        }
        return best
    }

    /** Small enough never to cross a match band (bands are 100+ apart), so it only reorders ties. */
    private fun penalty(entry: Entry): Int =
        (if (WordFamilies.isDerived(entry)) DERIVED_PENALTY else 0) + (if (entry.isRare) RARE_PENALTY else 0)

    /** Common (core) words rank first within a band: "bahay" the house before obscure homographs. */
    private fun bonus(entry: Entry, language: Language): Int =
        if (entry.coreRankFor(language) != null || (language == Language.ENGLISH && entry.isCore)) CORE_BONUS else 0

    private fun score(variant: Variant, q: String, queryTokens: List<String>): Int {
        val words = variant.words
        return score(variant.text, words, q, queryTokens)
    }

    private fun score(variant: String, words: List<String>, q: String, queryTokens: List<String>): Int {
        if (variant == q) return EXACT
        if (variant.startsWith(q)) return PREFIX
        if (words.any { it == q }) return WORD
        if (words.any { it.startsWith(q) }) return WORD_PREFIX
        if (variant.contains(q)) return CONTAINS
        if (queryTokens.size > 1 && queryTokens.all { token -> words.any { it.startsWith(token) } }) return ALL_TOKENS
        return 0
    }

    companion object {
        const val EXACT = 1000
        const val PREFIX = 800
        const val WORD = 700
        const val WORD_PREFIX = 600
        const val CONTAINS = 400
        const val ALL_TOKENS = 300
        const val DERIVED_PENALTY = 30
        const val RARE_PENALTY = 60
        const val CORE_BONUS = 30
    }
}
