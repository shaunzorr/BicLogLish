package com.bicloglish.core.study

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Simplified SM-2 scheduler.
 * AGAIN makes the card due again today (the session re-shows it); other grades push the due date out,
 * growing roughly by the card's ease factor each successful review.
 */
object SrsScheduler {
    const val START_EASE = 2.5
    const val MIN_EASE = 1.3
    const val MAX_EASE = 3.0

    fun review(
        previous: ReviewState?,
        entryId: String,
        grade: Grade,
        today: Long,
        deck: Deck = previous?.deck ?: Deck.BIKOL,
    ): ReviewState {
        val state = previous ?: ReviewState(
            entryId = entryId, intervalDays = 0, ease = START_EASE, dueDay = today,
            reps = 0, lapses = 0, introducedDay = today, lastReviewedDay = today, deck = deck,
        )
        val (interval, ease) = when (grade) {
            Grade.AGAIN -> 0 to (state.ease - 0.2)
            Grade.HARD -> when (state.reps) {
                0 -> 1
                else -> max(1, (state.intervalDays * 1.2).roundToInt())
            } to (state.ease - 0.15)
            Grade.GOOD -> when (state.reps) {
                0 -> 1
                1 -> 3
                else -> max(state.intervalDays + 1, (state.intervalDays * state.ease).roundToInt())
            } to state.ease
            Grade.EASY -> when (state.reps) {
                0 -> 4
                else -> max(state.intervalDays + 2, (state.intervalDays * state.ease * 1.3).roundToInt())
            } to (state.ease + 0.15)
        }
        return state.copy(
            intervalDays = interval,
            ease = ease.coerceIn(MIN_EASE, MAX_EASE),
            dueDay = today + interval,
            reps = if (grade == Grade.AGAIN) 0 else state.reps + 1,
            lapses = if (grade == Grade.AGAIN && previous != null && previous.reps > 0) state.lapses + 1 else state.lapses,
            lastReviewedDay = today,
            misses = if (grade == Grade.AGAIN) state.misses + 1 else state.misses,
            streak = if (grade == Grade.AGAIN) 0 else state.streak + 1,
        )
    }

    /** Short label for the interval a grade would give, e.g. "now", "1d", "2w", "3mo". */
    fun previewLabel(previous: ReviewState?, grade: Grade, today: Long): String {
        val days = review(previous, previous?.entryId ?: "", grade, today).intervalDays
        return when {
            days == 0 -> "now"
            days < 14 -> "${days}d"
            days < 60 -> "${days / 7}w"
            days < 365 -> "${days / 30}mo"
            else -> "${days / 365}y"
        }
    }
}
