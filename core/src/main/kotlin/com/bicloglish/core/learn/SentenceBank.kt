package com.bicloglish.core.learn

import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.model.UsageExample
import com.bicloglish.core.search.TextNormalizer

/**
 * Real sentences for the study words, several per word, from assets/sentences.tsv
 * (lang, word, text, english). Built by tools/build_study_deck.py.
 */
class SentenceBank(private val byWord: Map<String, List<UsageExample>>) {

    /** [entry]'s sentences in [language]; its dictionary example when the bank has none. */
    fun of(entry: Entry, language: Language): List<UsageExample> {
        val code = code(language) ?: return emptyList()
        val found = AnswerChecker.acceptedAnswers(entry.accepted(language)).flatMap { byWord["$code:${key(it)}"].orEmpty() }.distinct()
        return found.ifEmpty { listOfNotNull(entry.example(language)) }
    }

    companion object {
        val EMPTY = SentenceBank(emptyMap())

        fun parse(text: String): SentenceBank = SentenceBank(
            text.lineSequence().drop(1).mapNotNull { line ->
                val cells = line.trimEnd('\r').split('\t')
                if (cells.size < 4) return@mapNotNull null
                val language = Language.entries.firstOrNull { code(it) == cells[0] } ?: return@mapNotNull null
                "${cells[0]}:${key(cells[1])}" to UsageExample(language, cells[2], cells[3])
            }.groupBy({ it.first }, { it.second }),
        )

        private fun code(language: Language): String? = when (language) {
            Language.TAGALOG -> "tl"
            Language.BIKOL -> "bcl"
            Language.ENGLISH -> null
        }

        private fun key(word: String) = TextNormalizer.normalize(word).replace(" ", "")
    }
}
