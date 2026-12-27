package com.bicloglish.app.game

import com.bicloglish.app.data.ConfusionRepository
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.data.DictionarySnapshot
import com.bicloglish.app.data.StudyRepository
import com.bicloglish.core.confusion.AnswerIndex
import com.bicloglish.core.confusion.ConfusionDetector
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
     * If [typed] is another word in [language] than [target]'s, records the pair for [deck] and returns
     * that word. English answers are skipped: there a different word is usually a fair synonym.
     */
    suspend fun check(deck: Deck, target: Entry, typed: String, language: Language): Entry? {
        if (language == Language.ENGLISH || typed.isBlank()) return null
        return withContext(Dispatchers.Default) {
            val snapshot = dictionary.snapshot.value
            val index = index(snapshot, language)
            val states = study.loadedStates()
            val learning = states.values.filter { it.deck == deck }.mapNotNull { snapshot.entry(it.entryId) }
            // Prefer words you're learning, then core words, when several are spelled the same.
            val other = ConfusionDetector.detect(typed, target, index, learning) { e ->
                when {
                    ReviewState.keyOf(deck, e.id) in states -> 0
                    e.coreRankFor(language) != null -> 1
                    else -> 2
                }
            } ?: return@withContext null
            confusions.record(deck, target.id, other.id, LocalDate.now().toEpochDay())
            other
        }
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
