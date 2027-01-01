package com.bicloglish.core.study

import com.bicloglish.core.model.Entry

/**
 * Words you have said you do or don't want to study, by review-state key ("tl:entryId"). Anything you
 * haven't decided on follows the deck: words it has dropped stay out, and progress on them is kept.
 */
data class StudyChoices(val byKey: Map<String, Boolean> = emptyMap()) {

    fun studies(deck: Deck, entry: Entry): Boolean =
        byKey[ReviewState.keyOf(deck, entry.id)] ?: (entry.isUserEntry || deck.code !in entry.skippedIn)

    fun with(deck: Deck, entryId: String, study: Boolean): StudyChoices =
        StudyChoices(byKey + (ReviewState.keyOf(deck, entryId) to study))

    companion object {
        val EMPTY = StudyChoices()
    }
}

/** One line per word: "+" or "-", a tab, then the key. */
object StudyChoicesCodec {
    fun encode(choices: StudyChoices): String = buildString {
        choices.byKey.toSortedMap().forEach { (key, study) -> appendLine("${if (study) "+" else "-"}\t$key") }
    }

    fun decode(text: String): StudyChoices = StudyChoices(
        text.lineSequence().mapNotNull { line ->
            val key = line.substringAfter('\t', "").trim()
            when {
                key.isEmpty() -> null
                line.startsWith("+\t") -> key to true
                line.startsWith("-\t") -> key to false
                else -> null
            }
        }.toMap(),
    )
}
