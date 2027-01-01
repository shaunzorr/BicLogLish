package com.bicloglish.core.morphology

import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.model.PartOfSpeech

/** A breakdown with the root's dictionary entry, so the root can be shown with its meaning and opened. */
data class WordBreakdown(
    val language: Language,
    val breakdown: Breakdown,
    /** The root as the dictionary writes it (with accents), or the bare root. */
    val rootDisplay: String,
    val rootMeaning: String?,
    val rootEntryId: String?,
)

/**
 * Root + affix breakdowns for the dictionary's Tagalog and Bikol words. Roots are only accepted when they
 * are words in the dictionary, so the breakdown is grounded in real vocabulary.
 */
class WordBreakdowns(entries: List<Entry>) {

    private class RootInfo(val display: String, val english: String, val entryId: String, val priority: Int, val gloss: String) {
        val meaning: String get() = gloss.ifBlank { shortMeaning(english) }
    }

    /** Root key -> the content-word entries spelled that way (a key can be several words: ganda, gandá). */
    private val roots: Map<Language, Map<String, List<RootInfo>>> = listOf(Language.TAGALOG, Language.BIKOL).associateWith { language ->
        val map = HashMap<String, MutableList<RootInfo>>()
        for (entry in entries) {
            if (entry.isRare || entry.partOfSpeech !in rootParts) continue
            val field = entry.text(language)
            if (field.isBlank()) continue
            for (variant in field.split('/', ',', ';')) {
                val display = variant.substringBefore('(').trim()
                val key = MorphAnalyzer.clean(display) ?: continue
                // Prefer core words, then hand-made entries.
                val priority = (entry.coreRankFor(language) ?: NOT_CORE) + if (entry.origin.isBlank()) 0 else NOT_CORE / 2
                // The card meaning belongs to the card's word, not to others the row lists beside it.
                val gloss = entry.gloss.takeIf { MorphAnalyzer.clean(entry.card(language)) == key }.orEmpty()
                map.getOrPut(key) { mutableListOf() } += RootInfo(display, entry.english, entry.id, priority, gloss)
            }
        }
        map
    }

    private val analyzers = roots.mapValues { (language, known) -> MorphAnalyzer(language) { it in known } }

    /** Breakdowns of [entry]'s word(s) in [language]: one per variant that can be explained, at most two. */
    fun of(entry: Entry, language: Language): List<WordBreakdown> {
        val analyzer = analyzers[language] ?: return emptyList()
        val known = roots.getValue(language)
        // A deck word is broken down as its card shows it: halika, not the pumunta its row also lists.
        val field = if (language == Language.TAGALOG && entry.cardTagalog.isNotBlank()) entry.card(language) else entry.text(language)
        if (field.isBlank()) return emptyList()
        // The dictionary root belongs to the headword language only.
        val hint = entry.root.takeIf { language == entry.primaryLanguage && it.isNotBlank() }
        if (entry.partOfSpeech !in analysedParts) return emptyList()
        val isVerb = if (entry.partOfSpeech == PartOfSpeech.OTHER) null else entry.partOfSpeech == PartOfSpeech.VERB
        val isNoun = entry.partOfSpeech == PartOfSpeech.NOUN
        val hintKey = hint?.let(MorphAnalyzer::cleanRoot)
        return field.split('/', ',', ';')
            .map { it.substringBefore('(').trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .mapNotNull { variant ->
                val breakdown = analyzer.analyze(variant, hint, isVerb, isNoun) ?: return@mapNotNull null
                // Of the words spelled like the root, the one closest in meaning to this word.
                // Then the meaning most entries give it (ganda: four say "beauty", one "garlic chive").
                val candidates = known[breakdown.root].orEmpty()
                val support = candidates.groupingBy { it.english }.eachCount()
                val info = candidates.maxWithOrNull(
                    compareBy<RootInfo> { overlap(it.english, entry.english) }
                        .thenBy { support.getValue(it.english) }
                        .thenByDescending { it.priority },
                )
                val related = info != null && overlap(info.english, entry.english) > 0
                // Prefixes like pang- or ka- on their own often only look like a split (panahon is not pan- + ahon):
                // keep those only when the root's meaning backs them up.
                if (isLoose(breakdown, isVerb) && !related && breakdown.root != hintKey) return@mapNotNull null
                WordBreakdown(
                    language = language,
                    breakdown = breakdown,
                    rootDisplay = info?.display ?: breakdown.root,
                    // An unrelated rare homograph's meaning (ganda = garlic chive) would mislead, so show none.
                    rootMeaning = info?.takeIf { related || it.priority < WIKTIONARY_ONLY || support.getValue(it.english) > 1 }?.meaning,
                    rootEntryId = info?.entryId?.takeIf { it != entry.id },
                )
            }
            .take(2)
    }

    private companion object {
        const val NOT_CORE = 100_000
        /** Priority of a root known only from a non-core Wiktionary entry. */
        const val WIKTIONARY_ONLY = NOT_CORE + NOT_CORE / 2

        val looseAlone = setOf("pang", "pan", "pam", "mang", "man", "mam", "nang", "nan", "nam", "ka", "taga", "para", "pa")

        /** A single prefix that often only looks like one. */
        fun isLoose(b: Breakdown, isVerb: Boolean?): Boolean {
            val only = b.affixes.singleOrNull() ?: return false
            if (only.position != AffixPosition.PREFIX) return false
            return only.form in looseAlone || (only.form == "i" && isVerb != true)
        }

        /** Function words (pronouns, particles, question words...) are learned whole, not split. */
        val analysedParts = setOf(PartOfSpeech.NOUN, PartOfSpeech.VERB, PartOfSpeech.ADJECTIVE, PartOfSpeech.OTHER)
        val rootParts = setOf(PartOfSpeech.NOUN, PartOfSpeech.VERB, PartOfSpeech.ADJECTIVE, PartOfSpeech.ADVERB, PartOfSpeech.OTHER)
        val stopWords = setOf("to", "a", "an", "the", "of", "or", "and", "be", "in", "on", "for", "something", "someone", "one")

        fun shortMeaning(english: String): String =
            english.split(" / ", ";").first().trim().let { if (it.length > 40) it.take(38).trimEnd() + "…" else it }

        fun words(text: String): Set<String> =
            text.lowercase().split(Regex("[^a-z]+")).filter { it.length > 2 && it !in stopWords }.map(::stem).toSet()

        /** Crude stem so "eaten" meets "eat" and "killing" meets "kill". */
        fun stem(word: String): String {
            for (ending in listOf("ness", "ing", "ed", "en", "er", "ly", "es", "s")) {
                if (word.endsWith(ending) && word.length - ending.length >= 3) return word.dropLast(ending.length)
            }
            return word
        }

        fun overlap(a: String, b: String): Int = (words(a) intersect words(b)).size
    }
}
