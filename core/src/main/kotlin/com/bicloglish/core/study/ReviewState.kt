package com.bicloglish.core.study

/**
 * Spaced-repetition memory for one entry. Days are epoch days (LocalDate.toEpochDay()).
 * [ease] is from the old SM-2 scheduler, kept so older files and app versions still read; [stability] and
 * [difficulty] are what [Fsrs] schedules with.
 */
data class ReviewState(
    val entryId: String,
    val intervalDays: Int,
    val ease: Double,
    val dueDay: Long,
    val reps: Int,
    val lapses: Int,
    val introducedDay: Long,
    val lastReviewedDay: Long,
    val deck: Deck = Deck.BIKOL,
    /** Every "Again" ever, new or not (lapses only counts forgetting a card once known). */
    val misses: Int = 0,
    /** Correct answers in a row since the last miss. */
    val streak: Int = 0,
    /** FSRS: days until recall chance falls to 90%; 0 for a word never reviewed with FSRS. */
    val stability: Double = 0.0,
    /** FSRS: how hard the word is for you, 1 (easy) to 10 (hard); 0 when unknown. */
    val difficulty: Double = 0.0,
    /** How much trouble the word is giving you now: up with each miss, down with each recall on a later day. */
    val trouble: Int = 0,
) {
    val key: String get() = keyOf(deck, entryId)

    fun isDue(today: Long): Boolean = dueDay <= today

    companion object {
        /** Map key for a state: the same word has separate memory in each deck. */
        fun keyOf(deck: Deck, entryId: String): String = "${deck.code}:$entryId"
    }
}

enum class Grade(val label: String) { AGAIN("Again"), HARD("Hard"), GOOD("Good"), EASY("Easy") }
