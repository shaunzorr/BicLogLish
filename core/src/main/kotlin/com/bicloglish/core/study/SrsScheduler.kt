package com.bicloglish.core.study

/**
 * Schedules reviews with [Fsrs]. "Again" makes the word due again today (the sitting re-shows it); other
 * grades set the next review for when your chance of recalling the word falls to the target retention.
 * Words last scheduled by the old SM-2 scheduler are converted on their next review.
 */
object SrsScheduler {
    /** Target chance of recalling a word when it comes due. 90% is the FSRS default. */
    const val DEFAULT_RETENTION = 0.9
    val RETENTION_CHOICES = listOf(0.85, 0.9, 0.95)

    fun review(
        previous: ReviewState?,
        entryId: String,
        grade: Grade,
        today: Long,
        deck: Deck = previous?.deck ?: Deck.BIKOL,
        retention: Double = DEFAULT_RETENTION,
    ): ReviewState {
        val memory = when {
            previous == null -> Fsrs.initial(grade)
            previous.stability > 0 -> Fsrs.next(Fsrs.Memory(previous.stability, previous.difficulty), grade, elapsed(previous, today))
            // Seen before but never with FSRS: start from what SM-2 knew.
            previous.reps > 0 || previous.intervalDays > 0 ->
                Fsrs.next(Fsrs.fromSm2(previous.intervalDays, previous.ease), grade, elapsed(previous, today))
            else -> Fsrs.initial(grade)
        }
        // The first day with a word, or after missing it earlier today, the answer was on screen minutes ago:
        // getting it right proves little, so it is checked again tomorrow whatever the model says.
        val gapDays = previous?.let { (today - it.lastReviewedDay).coerceAtLeast(0) } ?: 0
        val interval = when {
            grade == Grade.AGAIN -> 0
            gapDays == 0L -> 1
            else -> Fsrs.interval(memory.stability, retention)
        }
        val state = previous ?: ReviewState(
            entryId = entryId, intervalDays = 0, ease = LEGACY_EASE, dueDay = today,
            reps = 0, lapses = 0, introducedDay = today, lastReviewedDay = today, deck = deck,
        )
        return state.copy(
            intervalDays = interval,
            dueDay = today + interval,
            reps = if (grade == Grade.AGAIN) 0 else state.reps + 1,
            lapses = if (grade == Grade.AGAIN && previous != null && previous.reps > 0) state.lapses + 1 else state.lapses,
            lastReviewedDay = today,
            misses = if (grade == Grade.AGAIN) state.misses + 1 else state.misses,
            streak = if (grade == Grade.AGAIN) 0 else state.streak + 1,
            stability = memory.stability,
            difficulty = memory.difficulty,
            trouble = TroublePolicy.next(state.trouble, grade, gapDays),
        )
    }

    /** Short label for the interval a grade would give, e.g. "now", "1d", "2w", "3mo". */
    fun previewLabel(previous: ReviewState?, grade: Grade, today: Long, retention: Double = DEFAULT_RETENTION): String {
        val days = review(previous, previous?.entryId ?: "", grade, today, retention = retention).intervalDays
        return when {
            days == 0 -> "now"
            days < 14 -> "${days}d"
            days < 60 -> "${days / 7}w"
            days < 365 -> "${days / 30}mo"
            else -> "${days / 365}y"
        }
    }

    /** Chance (0-1) you'd recall the word today, or null for a word never reviewed with FSRS. */
    fun recallChance(state: ReviewState, today: Long): Double? =
        state.stability.takeIf { it > 0 }?.let { Fsrs.retrievability(elapsed(state, today), it) }

    private fun elapsed(state: ReviewState, today: Long): Double = (today - state.lastReviewedDay).coerceAtLeast(0).toDouble()

    /** SM-2's ease is kept in the file for older versions; FSRS doesn't use it. */
    private const val LEGACY_EASE = 2.5
}
