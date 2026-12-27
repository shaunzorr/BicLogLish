package com.bicloglish.core.confusion

import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import kotlin.random.Random

/** One drill question: two options, one right. */
data class DrillQuestion(
    val prompt: String,
    val promptLanguage: Language,
    val options: List<String>,
    val optionLanguage: Language,
    val correct: Int,
    val entryId: String,
)

/**
 * Builds a contrast drill for two words you mix up: after studying them side by side, quick
 * "which one means X?" and "what does Y mean?" questions about both, in random order. Seeing the pair
 * together, answering about each, is what makes the difference stick (discrimination practice).
 */
object PairDrill {
    fun build(a: Entry, b: Entry, language: Language, random: Random = Random.Default): List<DrillQuestion> {
        val words = listOf(a, b)
        fun word(e: Entry) = e.text(language).substringBefore('/').trim()
        fun meaning(e: Entry) = e.english.split(" / ", ";").first().trim()

        fun pickWord(e: Entry): DrillQuestion {
            val options = words.map(::word).shuffled(random)
            return DrillQuestion(meaning(e), Language.ENGLISH, options, language, options.indexOf(word(e)), e.id)
        }
        fun pickMeaning(e: Entry): DrillQuestion {
            val options = words.map(::meaning).shuffled(random)
            return DrillQuestion(word(e), language, options, Language.ENGLISH, options.indexOf(meaning(e)), e.id)
        }
        // Producing the word (meaning -> word) is the direction that matters for speaking, so it comes twice.
        val questions = listOf(pickWord(a), pickWord(b), pickMeaning(a), pickMeaning(b), pickWord(a), pickWord(b))
        return spreadOut(questions.shuffled(random))
    }

    /**
     * Avoids the same prompt twice in a row: each time, take a question whose prompt differs from the last,
     * from the prompt with the most questions left (so the order never paints itself into a corner).
     */
    private fun spreadOut(qs: List<DrillQuestion>): List<DrillQuestion> {
        val left = qs.toMutableList()
        val out = mutableListOf<DrillQuestion>()
        while (left.isNotEmpty()) {
            val counts = left.groupingBy { it.prompt }.eachCount()
            val next = left.filter { it.prompt != out.lastOrNull()?.prompt }.maxByOrNull { counts.getValue(it.prompt) } ?: left.first()
            out += next
            left.remove(next)
        }
        return out
    }
}
