package com.bicloglish.core.listen

import com.bicloglish.core.model.Entry

enum class ListenStep {
    /** Hear the word, type what it means. */
    WORD,
    /** Missed it: hear it again and pick the meaning from four. */
    PICK,
    /** Hear a whole sentence with the word in it, pick what was said. */
    SENTENCE,
}

data class ListenCard(val entry: Entry, val step: ListenStep)

/**
 * A listening round: each word is heard alone, then inside a sentence at natural length. Recognising a word
 * by ear is a separate skill from reading or typing it, so this never touches the review schedule.
 */
data class ListeningSitting(
    val queue: List<ListenCard>,
    val total: Int,
    val withSentence: Set<String>,
    val done: Set<String> = emptySet(),
    val answered: Int = 0,
    val sentenceMisses: Map<String, Int> = emptyMap(),
) {
    val current: ListenCard? get() = queue.firstOrNull()
    val isFinished: Boolean get() = queue.isEmpty()

    fun advance(correct: Boolean): ListeningSitting {
        val card = current ?: return this
        val id = card.entry.id
        val missed = (sentenceMisses[id] ?: 0) + if (card.step == ListenStep.SENTENCE && !correct) 1 else 0
        val next: Pair<ListenStep, Int>? = when (card.step) {
            ListenStep.WORD -> when {
                !correct -> ListenStep.PICK to 1
                id in withSentence -> ListenStep.SENTENCE to 3
                else -> null
            }
            ListenStep.PICK -> if (correct) ListenStep.WORD to 3 else ListenStep.PICK to 1
            // A sentence holds other words too: two tries, then move on.
            ListenStep.SENTENCE -> if (!correct && missed < SENTENCE_TRIES) ListenStep.SENTENCE to 3 else null
        }
        val rest = queue.drop(1).toMutableList()
        next?.let { (step, gap) -> rest.add(gap.coerceAtMost(rest.size), ListenCard(card.entry, step)) }
        return copy(
            queue = rest,
            done = if (next == null) done + id else done,
            answered = answered + 1,
            sentenceMisses = sentenceMisses + (id to missed),
        )
    }

    companion object {
        private const val SENTENCE_TRIES = 2

        fun start(words: List<Entry>, hasSentence: (Entry) -> Boolean): ListeningSitting {
            val distinct = words.distinctBy { it.id }
            return ListeningSitting(
                queue = distinct.map { ListenCard(it, ListenStep.WORD) },
                total = distinct.size,
                withSentence = distinct.filter(hasSentence).mapTo(HashSet()) { it.id },
            )
        }
    }
}
