package com.bicloglish.core.learn

import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.search.TextDistance
import kotlin.random.Random

/** A pick-from-four question: [options] in display order, [correct] is the index of the right one. */
data class Choice(val options: List<String>, val correct: Int)

/**
 * Builds pick-from-four questions. Distractors are real words of the same kind (same part of speech
 * first), but never look-alikes or synonyms of the answer: this step is a stepping stone to recall, so it
 * should be passable by knowing the word, not a trap (similar words learned together interfere).
 */
object ChoiceBuilder {
    fun build(target: Entry, pool: List<Entry>, answer: Language, random: Random = Random.Default, count: Int = 4): Choice {
        if (target.isGrammarWord(answer)) return grammar(target, pool, answer, random, count)
        val right = target.card(answer)
        val rightKeys = AnswerChecker.acceptedAnswers(target.accepted(answer)).map(AnswerChecker::key).toSet()
        val targetMeaning = meaningWords(meaningOf(target))

        fun usable(e: Entry): Boolean {
            val text = e.card(answer)
            if (e.id == target.id || e.usage.isNotEmpty() || e.usageBikol.isNotEmpty() || text.isBlank()) return false
            val keys = AnswerChecker.acceptedAnswers(text).map(AnswerChecker::key)
            if (keys.any { it in rightKeys }) return false
            if (keys.any { k -> rightKeys.any { r -> TextDistance.looksAlike(k, r) } }) return false
            // A synonym would be marked wrong while being right.
            if (answer != Language.ENGLISH && meaningWords(meaningOf(e)).intersect(targetMeaning).isNotEmpty()) return false
            if (answer == Language.ENGLISH && meaningWords(text).intersect(targetMeaning).isNotEmpty()) return false
            return true
        }

        val candidates = pool.asSequence().filter(::usable).distinctBy { AnswerChecker.key(it.card(answer)) }.toList().shuffled(random)
        val sameKind = candidates.filter { it.partOfSpeech == target.partOfSpeech }
        val distractors = (sameKind + candidates).distinctBy { it.id }.take(count - 1).map { it.card(answer) }
        val options = (distractors + right).shuffled(random)
        return Choice(options, options.indexOf(right))
    }

    /** Options for a grammar word in a sentence: the markers, which only one of can fit. */
    private fun grammar(target: Entry, pool: List<Entry>, answer: Language, random: Random, count: Int): Choice {
        val right = target.card(answer)
        val interchangeable = setOf(setOf("an", "su"), setOf("ng", "nang"))
        val others = pool.filter { it.usage(answer) == "m" && it.id != target.id && it.card(answer).isNotBlank() }
            .map { it.card(answer) }
            .filter { !it.equals(right, ignoreCase = true) && setOf(it.lowercase(), right.lowercase()) !in interchangeable }
            .distinctBy { it.lowercase() }.shuffled(random).take(count - 1)
        val options = (others + right).shuffled(random)
        return Choice(options, options.indexOf(right))
    }

    private fun meaningOf(e: Entry) = e.gloss.ifBlank { e.english }

    private val stop = setOf("to", "a", "an", "the", "of", "or", "and", "be", "in", "on", "for", "something", "someone", "one", "is")

    private fun meaningWords(text: String): Set<String> =
        text.lowercase().split(Regex("[^a-z]+")).filter { it.length > 2 && it !in stop }.toSet()
}
