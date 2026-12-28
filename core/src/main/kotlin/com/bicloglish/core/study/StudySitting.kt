package com.bicloglish.core.study

import com.bicloglish.core.model.Entry

data class SittingCard(val entry: Entry, val step: StudyStep)

/**
 * One review sitting as a queue of (word, step). Answering moves the card up or down [StudyLadder] and
 * puts it back a few cards later; the sitting ends when every word has been recalled correctly once.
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
) {
    val current: SittingCard? get() = queue.firstOrNull()
    val isFinished: Boolean get() = queue.isEmpty()

    /** True the first time a new word is recorded on the schedule (it then counts as introduced). */
    fun isFirstGradeOfNew(entryId: String): Boolean = entryId in newIds && entryId !in graded

    fun advance(outcome: StepOutcome): StudySitting {
        val card = current ?: return this
        val rest = queue.drop(1)
        val next = StudyLadder.next(card.step, outcome)
        val queue = if (next == null) rest else {
            val (step, gap) = next
            rest.toMutableList().apply { add(gap.coerceAtMost(size), SittingCard(card.entry, step)) }
        }
        return copy(
            queue = queue,
            done = if (next == null) done + card.entry.id else done,
            graded = if (card.step.isGraded) graded + card.entry.id else graded,
            answered = answered + 1,
        )
    }

    companion object {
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
            return StudySitting(cards, newIds)
        }
    }
}
