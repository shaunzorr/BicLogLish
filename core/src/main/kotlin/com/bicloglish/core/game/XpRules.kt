package com.bicloglish.core.game

import com.bicloglish.core.learn.AnswerVerdict
import com.bicloglish.core.study.Grade

/** Every number that turns studying into XP, in one place so it can be tuned. */
object XpRules {
    const val TYPED_CORRECT_BONUS = 5
    const val TYPED_CLOSE_BONUS = 2
    const val NEW_WORD_BONUS = 5
    const val GOAL_MET_BONUS = 50
    const val SESSION_COMPLETE_BONUS = 20
    const val PERFECT_SESSION_BONUS = 50
    const val PERFECT_SESSION_MIN_CARDS = 10

    /** Combo counts at which a milestone fires (banner, sound, burst). */
    val comboMilestones = listOf(5, 10, 20, 30, 50, 75, 100)

    fun baseXp(grade: Grade): Int = when (grade) {
        Grade.AGAIN -> 2
        Grade.HARD -> 6
        Grade.GOOD -> 10
        Grade.EASY -> 12
    }

    fun typedBonus(verdict: AnswerVerdict?): Int = when (verdict) {
        AnswerVerdict.CORRECT -> TYPED_CORRECT_BONUS
        AnswerVerdict.CLOSE -> TYPED_CLOSE_BONUS
        else -> 0
    }

    /** Multiplier for a streak of [combo] correct answers in a row. */
    fun multiplier(combo: Int): Float = when {
        combo >= 20 -> 3f
        combo >= 10 -> 2f
        combo >= 5 -> 1.5f
        else -> 1f
    }

    /** The XP one answer is worth. Free practice earns half, so reviews stay the main event. */
    fun answerXp(grade: Grade, verdict: AnswerVerdict?, isNew: Boolean, combo: Int, practice: Boolean): Int {
        val base = baseXp(grade) + typedBonus(verdict) + if (isNew) NEW_WORD_BONUS else 0
        val boosted = if (grade == Grade.AGAIN) base.toFloat() else base * multiplier(combo)
        val xp = if (practice) boosted / 2 else boosted
        return xp.toInt().coerceAtLeast(1)
    }
}
