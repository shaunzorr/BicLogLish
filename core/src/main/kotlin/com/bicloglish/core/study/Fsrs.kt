package com.bicloglish.core.study

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * FSRS-5 (Free Spaced Repetition Scheduler), the model Anki adopted in 2023. It tracks two numbers per
 * word: stability (days until recall chance falls to 90%) and difficulty (1-10). Each answer updates them
 * from how long it had been and how well you knew it, and the next review is set for when your chance of
 * recalling the word drops to the target retention. Benchmarked on hundreds of millions of real reviews,
 * it needs noticeably fewer reviews than SM-2 for the same retention.
 *
 * Parameters are the published FSRS-5 defaults (trained on many users' data); they are not fitted to you.
 */
object Fsrs {
    /** FSRS-5 default parameters w0..w18. */
    val W = doubleArrayOf(
        0.4072, 1.1829, 3.1262, 15.4722, 7.2102, 0.5316, 1.0651, 0.0234, 1.616, 0.1544,
        1.0824, 1.9813, 0.0953, 0.2975, 2.2042, 0.2407, 2.9466, 0.5034, 0.6567,
    )

    private const val DECAY = -0.5
    /** Chosen so that retrievability is exactly 90% when elapsed days == stability. */
    private const val FACTOR = 19.0 / 81.0
    const val MIN_DIFFICULTY = 1.0
    const val MAX_DIFFICULTY = 10.0
    private const val MIN_STABILITY = 0.01
    const val MAX_INTERVAL = 36_500

    data class Memory(val stability: Double, val difficulty: Double)

    /** FSRS rating: Again 1, Hard 2, Good 3, Easy 4. */
    private fun rating(grade: Grade): Int = grade.ordinal + 1

    /** Chance of recalling a word with [stability] after [elapsedDays]. */
    fun retrievability(elapsedDays: Double, stability: Double): Double =
        (1 + FACTOR * elapsedDays / stability).pow(DECAY)

    /** Days until recall chance falls to [retention]. */
    fun interval(stability: Double, retention: Double): Int {
        val days = stability / FACTOR * (retention.pow(1 / DECAY) - 1)
        return days.roundToInt().coerceIn(1, MAX_INTERVAL)
    }

    fun initial(grade: Grade): Memory = Memory(initialStability(grade), initialDifficulty(rating(grade)))

    /**
     * The memory after answering [grade] [elapsedDays] days after the last review. Same-day answers
     * (elapsed 0) use FSRS-5's short-term formula.
     */
    fun next(memory: Memory, grade: Grade, elapsedDays: Double): Memory {
        val g = rating(grade)
        val d = nextDifficulty(memory.difficulty, g)
        val s = when {
            elapsedDays < 1 -> memory.stability * exp(W[17] * (g - 3 + W[18]))
            grade == Grade.AGAIN -> forgetStability(memory, retrievability(elapsedDays, memory.stability))
            else -> recallStability(memory, g, retrievability(elapsedDays, memory.stability))
        }
        return Memory(s.coerceIn(MIN_STABILITY, MAX_INTERVAL.toDouble()), d)
    }

    private fun initialStability(grade: Grade): Double = max(W[rating(grade) - 1], MIN_STABILITY)

    private fun initialDifficulty(g: Int): Double =
        (W[4] - exp(W[5] * (g - 1)) + 1).coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY)

    private fun nextDifficulty(d: Double, g: Int): Double {
        val delta = -W[6] * (g - 3)
        val damped = d + delta * (10 - d) / 9 // linear damping: changes shrink near the top
        val reverted = W[7] * initialDifficulty(4) + (1 - W[7]) * damped // mean reversion
        return reverted.coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY)
    }

    private fun recallStability(m: Memory, g: Int, r: Double): Double {
        val hardPenalty = if (g == 2) W[15] else 1.0
        val easyBonus = if (g == 4) W[16] else 1.0
        return m.stability * (
            exp(W[8]) * (11 - m.difficulty) * m.stability.pow(-W[9]) *
                (exp(W[10] * (1 - r)) - 1) * hardPenalty * easyBonus + 1
            )
    }

    private fun forgetStability(m: Memory, r: Double): Double {
        val s = W[11] * m.difficulty.pow(-W[12]) * ((m.stability + 1).pow(W[13]) - 1) * exp(W[14] * (1 - r))
        return min(s, m.stability)
    }

    /**
     * A starting memory for a word scheduled by the old SM-2 scheduler: its interval stands in for
     * stability (SM-2 aimed at roughly 90% recall too) and its ease for difficulty.
     */
    fun fromSm2(intervalDays: Int, ease: Double): Memory = Memory(
        stability = max(intervalDays.toDouble(), 0.5),
        difficulty = (5 + (2.5 - ease) * (4 / 1.2)).coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY),
    )
}
