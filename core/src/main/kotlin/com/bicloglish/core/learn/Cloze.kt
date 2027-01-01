package com.bicloglish.core.learn

import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.model.UsageExample
import com.bicloglish.core.search.TextNormalizer

/** A sentence with the word blanked out: "Gusto kong ___ ng mangga." The answer is the word as written there. */
data class Cloze(val before: String, val after: String, val answer: String, val translation: String)

object ClozeBuilder {
    private val token = Regex("[\\p{L}'’-]+")

    /**
     * Blanks [entry]'s word out of [example], if the example uses it as written (any accepted spelling).
     * Inflected forms are not guessed: no exact match, no cloze.
     */
    fun build(entry: Entry, example: UsageExample): Cloze? {
        if (example.english.isBlank()) return null
        // Single words only (hyphens allowed: mag-aral), compared without accents or hyphens.
        val wanted = AnswerChecker.acceptedAnswers(entry.accepted(example.language))
            .filter { !it.trim().contains(' ') }
            .map(::key)
            .filter { it.isNotEmpty() }
            .toSet()
        if (wanted.isEmpty()) return null
        val match = token.findAll(example.text).filter { key(it.value) in wanted }.toList()
            // The word twice in one sentence would give the answer away.
            .singleOrNull() ?: return null
        return Cloze(
            before = example.text.substring(0, match.range.first),
            after = example.text.substring(match.range.last + 1),
            answer = match.value,
            translation = example.english,
        )
    }

    fun build(entry: Entry, language: Language): Cloze? = entry.example(language)?.let { build(entry, it) }

    /** Every fill-in the sentences allow, so a word isn't always tested with the same one. */
    fun all(entry: Entry, language: Language, sentences: SentenceBank): List<Cloze> =
        sentences.of(entry, language).mapNotNull { build(entry, it) }

    private fun key(word: String): String = TextNormalizer.normalize(word).replace(" ", "")
}
