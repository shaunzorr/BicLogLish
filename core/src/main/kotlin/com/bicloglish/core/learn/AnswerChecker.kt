package com.bicloglish.core.learn

import com.bicloglish.core.search.TextNormalizer
import com.bicloglish.core.study.Grade

enum class AnswerVerdict(val suggestedGrade: Grade) {
    CORRECT(Grade.GOOD),
    /** Right word with a small typo. */
    CLOSE(Grade.HARD),
    WRONG(Grade.AGAIN),
}

data class AnswerCheck(val verdict: AnswerVerdict, val typed: String, val closestAnswer: String?)

/**
 * Marks a typed answer against a dictionary field such as "Ika / Ka" or "to eat; to consume".
 * Ignores case, accents, glottal-stop marks, hyphens and spacing; accepts any listed variant;
 * allows a small typo (1 letter from 4 letters, 2 from 8) as "close".
 */
object AnswerChecker {
    private val parenthetical = Regex("""\([^)]*\)""")
    private val separators = Regex("[/,;]")
    private val leadingFiller = Regex("""^(to|a|an|the|si|an|su|mga)\s+""")

    fun acceptedAnswers(answer: String): List<String> =
        answer.replace(parenthetical, " ")
            .split(separators)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf(answer) }

    fun check(typed: String, answer: String): AnswerCheck {
        val typedKey = key(typed)
        if (typedKey.isEmpty()) return AnswerCheck(AnswerVerdict.WRONG, typed, null)
        var best: Pair<String, Int>? = null
        for (accepted in acceptedAnswers(answer)) {
            val distance = levenshtein(typedKey, key(accepted))
            if (best == null || distance < best.second) best = accepted to distance
        }
        val (closest, distance) = best ?: return AnswerCheck(AnswerVerdict.WRONG, typed, null)
        val verdict = when {
            distance == 0 -> AnswerVerdict.CORRECT
            distance <= tolerance(key(closest).length) -> AnswerVerdict.CLOSE
            else -> AnswerVerdict.WRONG
        }
        return AnswerCheck(verdict, typed, closest)
    }

    /** Comparison key: normalised, filler words dropped, no spaces ("mag-kakán" == "magkakan"). */
    internal fun key(text: String): String =
        TextNormalizer.normalize(text).replace(leadingFiller, "").replace(" ", "")

    private fun tolerance(length: Int): Int = when {
        length >= 8 -> 2
        length >= 4 -> 1
        else -> 0
    }

    private fun levenshtein(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val current = IntArray(b.length + 1)
            current[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + cost)
            }
            previous = current
        }
        return previous[b.length]
    }
}

/** How a review card is answered. Stored by name, so don't rename values. */
enum class AnswerMode(val label: String, val description: String) {
    TYPE("Type it", "Type the answer before seeing it. Harder, but trains recall, which is what speaking needs."),
    FLIP("Flip card", "Think of the answer, flip, and grade yourself. Faster, but easier to fool yourself."),
}
