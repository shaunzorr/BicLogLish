package com.bicloglish.core.study

/** Spaced-repetition memory for one entry. Days are epoch days (LocalDate.toEpochDay()). */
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
) {
    val key: String get() = keyOf(deck, entryId)

    fun isDue(today: Long): Boolean = dueDay <= today

    companion object {
        /** Map key for a state: the same word has separate memory in each deck. */
        fun keyOf(deck: Deck, entryId: String): String = "${deck.code}:$entryId"
    }
}

enum class Grade(val label: String) { AGAIN("Again"), HARD("Hard"), GOOD("Good"), EASY("Easy") }
