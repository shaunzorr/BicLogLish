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
) {
    fun isDue(today: Long): Boolean = dueDay <= today
}

enum class Grade(val label: String) { AGAIN("Again"), HARD("Hard"), GOOD("Good"), EASY("Easy") }
