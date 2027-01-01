package com.bicloglish.core.study

import com.bicloglish.core.model.Entry

data class SittingCard(val entry: Entry, val step: StudyStep)

/**
 * One review sitting as a queue of (word, step). Answering moves the card up or down [StudyLadder] and
 * puts it back a few cards later; the sitting ends when every word
 * has been recalled: once if you knew it cold, twice (spaced out) if it was new or you missed it.
 */
data class StudySitting(
    val queue: List<SittingCard>,
    val newIds: Set<String>,
    /** Words in the sitting. */
    val total: Int = queue.map { it.entry.id }.distinct().size,
    /** Words recalled correctly this sitting. */
    val done: Set<String> = emptySet(),
    /** Words whose answer has been recorded on the schedule at least once this sitting. */
    val graded: Set<String> = emptySet(),
    /** Exercises answered, all steps. */
    val answered: Int = 0,
    /** Trouble each word brought into the sitting ([ReviewState.trouble]). */
    val trouble: Map<String, Int> = emptyMap(),
    /** Wrong answers per word this sitting, choices included. */
    val misses: Map<String, Int> = emptyMap(),
    /** Correct recalls per word since its last miss. */
    val recalls: Map<String, Int> = emptyMap(),
    /** Words that started with studying: never recalled before this sitting. */
    val studiedFirst: Set<String> = emptySet(),
) {
    val current: SittingCard? get() = queue.firstOrNull()
    val isFinished: Boolean get() = queue.isEmpty()

    /** True the first time a new word is recorded on the schedule (it then counts as introduced). */
    fun isFirstGradeOfNew(entryId: String): Boolean = entryId in newIds && entryId !in graded

    fun advance(outcome: StepOutcome): StudySitting {
        val card = current ?: return this
        val id = card.entry.id
        val rest = queue.drop(1)
        val wrong = outcome == StepOutcome.WRONG
        val missed = (misses[id] ?: 0) + if (wrong) 1 else 0
        val recalled = when {
            wrong -> 0
            card.step.isGraded -> (recalls[id] ?: 0) + 1
            else -> recalls[id] ?: 0
        }
        val needsRescue = missed >= StudyLadder.SITTING_MISSES || (trouble[id] ?: 0) + missed >= TroublePolicy.STRUGGLING
        // With nothing left to put in between, a second recall would only test the last few seconds.
        val needsSecond = recalled < 2 && (missed > 0 || id in studiedFirst) && rest.size >= MIN_CARDS_BETWEEN_RECALLS
        val next = StudyLadder.next(card.step, outcome, needsRescue, needsSecond)
        val queue = if (next == null) rest else {
            val (step, gap) = next
            rest.toMutableList().apply { add(gap.coerceAtMost(size), SittingCard(card.entry, step)) }
        }
        return copy(
            queue = queue,
            done = if (next == null) done + id else done,
            graded = if (card.step.isGraded) graded + id else graded,
            answered = answered + 1,
            misses = misses + (id to missed),
            recalls = recalls + (id to recalled),
        )
    }

    /** Drops a word you don't want to study. */
    fun without(entryId: String): StudySitting =
        copy(queue = queue.filterNot { it.entry.id == entryId }, total = total - if (entryId in done) 0 else 1)

    companion object {
        private const val MIN_CARDS_BETWEEN_RECALLS = 2

        fun start(
            due: List<Entry>,
            new: List<Entry>,
            states: Map<String, ReviewState>,
            deck: Deck,
            /** Where each card starts: [StudyLadder.firstStep] for reviews, [PracticeLadder.firstStep] for practice. */
            firstStep: (state: ReviewState?, isNew: Boolean, canUseContext: Boolean) -> StudyStep = StudyLadder::firstStep,
            canUseContext: (Entry) -> Boolean,
        ): StudySitting {
            val newIds = new.mapTo(HashSet()) { it.id }
            val cards = (due + new).distinctBy { it.id }.map { entry ->
                val state = states[ReviewState.keyOf(deck, entry.id)]
                SittingCard(entry, firstStep(state, entry.id in newIds, canUseContext(entry)))
            }
            return StudySitting(
                queue = cards,
                newIds = newIds,
                trouble = cards.associate { it.entry.id to (states[ReviewState.keyOf(deck, it.entry.id)]?.trouble ?: 0) },
                studiedFirst = cards.filter { it.step == StudyStep.MEET }.mapTo(HashSet()) { it.entry.id },
            )
        }
    }
}
