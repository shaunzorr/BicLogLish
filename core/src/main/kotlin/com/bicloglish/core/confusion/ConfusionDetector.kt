package com.bicloglish.core.confusion

import com.bicloglish.core.learn.AnswerCheck
import com.bicloglish.core.learn.AnswerChecker
import com.bicloglish.core.learn.AnswerVerdict
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.search.TextDistance

/** Every word in one language, looked up by its answer key (no accents, spaces or hyphens). */
class AnswerIndex(entries: List<Entry>, val language: Language) {
    private val byKey: Map<String, List<Entry>> = buildMap<String, MutableList<Entry>> {
        for (e in entries) {
            if (e.isRare) continue
            for (answer in AnswerChecker.acceptedAnswers(e.text(language))) {
                val key = AnswerChecker.key(answer)
                if (key.length >= 2) getOrPut(key) { mutableListOf() } += e
            }
        }
    }

    fun exact(typed: String): List<Entry> = byKey[AnswerChecker.key(typed)].orEmpty()
}

/**
 * Notices when a wrong typed answer is another real word: you typed "bilis" (speed) when the answer was
 * "bili" (buy). Those are the pairs worth drilling side by side.
 */
object ConfusionDetector {
    /** A marked answer, and the other real word that was typed instead, if any. */
    data class Marked(val check: AnswerCheck, val confusedWith: Entry?)

    /**
     * Marks [typed] against [expected]. What looks like a small typo is wrong when it exactly spells another
     * word you could mean: bilis (speed) is one letter from bili (buy), but not a misspelling of it.
     * @param isCommon words common enough, or studied, for that to be likely; a rare word is taken as a typo
     */
    fun mark(
        typed: String, expected: String, target: Entry, index: AnswerIndex, learning: Collection<Entry>,
        isCommon: (Entry) -> Boolean, prefer: (Entry) -> Int = { 0 },
    ): Marked {
        val check = AnswerChecker.check(typed, expected)
        val other = when (check.verdict) {
            AnswerVerdict.CORRECT -> null
            AnswerVerdict.CLOSE -> detect(typed, target, index, emptyList(), prefer)?.takeIf(isCommon)
            AnswerVerdict.WRONG -> detect(typed, target, index, learning, prefer)
        }
        return Marked(if (other == null) check else check.copy(verdict = AnswerVerdict.WRONG), other)
    }

    /**
     * The word you typed instead of [target], or null if what you typed isn't another word.
     * An exact match anywhere in the dictionary counts; a near miss (small typo) only against [learning],
     * the words you're studying, so random typos don't create pairs. Synonyms of the target are never a
     * confusion: they're a fair answer in the wrong form.
     */
    fun detect(typed: String, target: Entry, index: AnswerIndex, learning: Collection<Entry>, prefer: (Entry) -> Int = { 0 }): Entry? {
        val language = index.language
        val targetKeys = AnswerChecker.acceptedAnswers(target.text(language)).map(AnswerChecker::key).toSet()
        val typedKey = AnswerChecker.key(typed)
        if (typedKey.length < 2 || typedKey in targetKeys) return null
        fun eligible(e: Entry) = e.id != target.id && !sameMeaning(e, target) &&
            AnswerChecker.acceptedAnswers(e.text(language)).none { AnswerChecker.key(it) in targetKeys }
        index.exact(typed).filter(::eligible).minByOrNull(prefer)?.let { return it }
        return learning.asSequence()
            .filter(::eligible)
            .filter { e -> AnswerChecker.check(typed, e.text(language)).verdict == AnswerVerdict.CLOSE }
            .minByOrNull(prefer)
    }

    private val stop = setOf("to", "a", "an", "the", "of", "or", "and", "be", "in", "on", "for", "something", "someone", "one", "is")

    private fun meaning(text: String) = text.lowercase().split(Regex("[^a-z]+")).filter { it.length > 2 && it !in stop }.toSet()

    internal fun sameMeaning(a: Entry, b: Entry) = 
        (meaning(a.gloss.ifBlank { a.english }) intersect meaning(b.gloss.ifBlank { b.english })).isNotEmpty()
}

/** Look-alike words among the ones you're learning: likely to get mixed up even if you haven't yet. */
object LookAlikes {
    fun pairs(learning: List<Entry>, language: Language, limit: Int = 50): List<Pair<Entry, Entry>> {
        val keyed = learning.filterNot { it.isGrammarWord(language) }.map { e ->
            e to AnswerChecker.acceptedAnswers(e.text(language)).map(AnswerChecker::key).filter { it.length >= 3 }
        }.filter { it.second.isNotEmpty() }
        val out = mutableListOf<Pair<Entry, Entry>>()
        for (i in keyed.indices) {
            for (j in i + 1 until keyed.size) {
                val (a, ak) = keyed[i]
                val (b, bk) = keyed[j]
                if (!ConfusionDetector.sameMeaning(a, b) && ak.none { it in bk } && ak.any { x -> bk.any { y -> x != y && TextDistance.looksAlike(x, y) } }) {
                    out += a to b
                    if (out.size >= limit) return out
                }
            }
        }
        return out
    }
}
