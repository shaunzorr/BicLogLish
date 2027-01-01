package com.bicloglish.app.game

import com.bicloglish.app.data.ConfusionRepository
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.data.DictionarySnapshot
import com.bicloglish.app.data.StudyRepository
import com.bicloglish.core.confusion.AnswerIndex
import com.bicloglish.core.confusion.ConfusionDetector
import com.bicloglish.core.learn.AnswerChecker
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.ReviewState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * Checks wrong typed answers for mix-ups with another real word and records the pair. Used by reviews and
 * free practice alike.
 */
class ConfusionTracker(
    private val dictionary: DictionaryRepository,
    private val study: StudyRepository,
    private val confusions: ConfusionRepository,
) {
    private var cachedFor: DictionarySnapshot? = null
    private var indexes: Map<Language, AnswerIndex> = emptyMap()

    /**
     * Marks [typed] against [expected], and records a mix-up for [deck] when it is another real word.
     * English answers are never mix-ups: a different word there is usually a fair synonym.
     */
    suspend fun mark(deck: Deck, target: Entry, typed: String, expected: String, language: Language): ConfusionDetector.Marked {
        // Grammar words are marked in a sentence; "ang for ng" isn't a pair a definition drill can fix.
        if (language == Language.ENGLISH || target.isGrammarWord(language)) return ConfusionDetector.Marked(AnswerChecker.check(typed, expected), null)
        return withContext(Dispatchers.Default) {
            val snapshot = dictionary.snapshot.value
            val states = study.loadedStates()
            fun isLearning(e: Entry) = ReviewState.keyOf(deck, e.id) in states
            fun isCore(e: Entry) = e.coreRankFor(language) != null
            val marked = ConfusionDetector.mark(
                typed, expected, target, index(snapshot, language),
                learning = states.values.filter { it.deck == deck }.mapNotNull { snapshot.entry(it.entryId) },
                isCommon = { isLearning(it) || isCore(it) },
                prefer = { if (isLearning(it)) 0 else if (isCore(it)) 1 else 2 },
            )
            marked.confusedWith?.let { confusions.record(deck, target.id, it.id, LocalDate.now().toEpochDay()) }
            marked
        }
    }

    /** Builds the word index ahead of the first answer, so checking is instant. */
    suspend fun warmUp(language: Language) {
        if (language != Language.ENGLISH) withContext(Dispatchers.Default) { index(dictionary.snapshot.value, language) }
    }

    @Synchronized
    private fun index(snapshot: DictionarySnapshot, language: Language): AnswerIndex {
        if (cachedFor !== snapshot) {
            cachedFor = snapshot
            indexes = emptyMap()
        }
        return indexes[language] ?: AnswerIndex(snapshot.entries, language).also { indexes = indexes + (language to it) }
    }
}
