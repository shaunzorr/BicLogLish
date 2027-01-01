package com.bicloglish.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bicloglish.core.learn.AnswerMode
import com.bicloglish.core.learn.FlashcardDirection
import com.bicloglish.core.progress.ActivityLog
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.NewCardSource
import com.bicloglish.core.study.Grade
import com.bicloglish.core.study.ReviewState
import com.bicloglish.core.study.SrsScheduler
import com.bicloglish.core.study.StudyChoices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Context.studySettingsDataStore by preferencesDataStore(name = "study_settings")

data class StudySettings(
    val newPerDay: Int = 10,
    val direction: FlashcardDirection = FlashcardDirection.ENGLISH_TO_BIKOL,
    val source: NewCardSource = NewCardSource.CORE,
    val answerMode: AnswerMode = AnswerMode.TYPE,
    /** Target chance of still knowing a word when it comes due (FSRS). Higher = more reviews. */
    val retention: Double = SrsScheduler.DEFAULT_RETENTION,
) {
    companion object {
        fun defaultFor(deck: Deck) = when (deck) {
            Deck.BIKOL -> StudySettings()
            Deck.TAGALOG -> StudySettings(direction = FlashcardDirection.ENGLISH_TO_TAGALOG)
        }
    }
}

/** Review memory (spaced repetition), daily activity, and per-language study settings. */
class StudyRepository(
    private val context: Context,
    private val reviewStore: ReviewStore,
    private val activityStore: ActivityStore,
    private val choicesStore: StudyChoicesStore,
    scope: CoroutineScope,
) {
    private val mutex = Mutex()
    private val _states = MutableStateFlow<Map<String, ReviewState>?>(null)
    private val _activity = MutableStateFlow<ActivityLog?>(null)
    private val _choices = MutableStateFlow<StudyChoices?>(null)

    /** Words you chose to study or skip; null until loaded. */
    val choices: StateFlow<StudyChoices?> = _choices.asStateFlow()

    /** Review states of every deck keyed by [ReviewState.key]; null until loaded. */
    val states: StateFlow<Map<String, ReviewState>?> = _states.asStateFlow()

    /** Cards answered per deck per day; null until loaded. */
    val activity: StateFlow<ActivityLog?> = _activity.asStateFlow()

    init {
        scope.launch {
            _choices.value = choicesStore.load()
            _states.value = reviewStore.load()
            _activity.value = activityStore.load()
        }
    }

    fun settings(deck: Deck): Flow<StudySettings> = context.studySettingsDataStore.data.map { p ->
        val default = StudySettings.defaultFor(deck)
        StudySettings(
            newPerDay = p[newPerDayKey(deck)] ?: default.newPerDay,
            direction = p[directionKey(deck)]
                ?.let { runCatching { FlashcardDirection.valueOf(it) }.getOrNull() }
                ?.takeIf { it.deck == deck } ?: default.direction,
            source = p[sourceKey(deck)]?.let { runCatching { NewCardSource.valueOf(it) }.getOrNull() } ?: default.source,
            answerMode = p[answerModeKey(deck)]?.let { runCatching { AnswerMode.valueOf(it) }.getOrNull() } ?: default.answerMode,
            retention = p[retentionKey(deck)]?.takeIf { it in 0.7..0.99 } ?: default.retention,
        )
    }

    suspend fun updateSettings(deck: Deck, transform: (StudySettings) -> StudySettings) {
        val next = transform(settings(deck).first())
        context.studySettingsDataStore.edit { p ->
            p[newPerDayKey(deck)] = next.newPerDay
            p[directionKey(deck)] = next.direction.name
            p[sourceKey(deck)] = next.source.name
            p[answerModeKey(deck)] = next.answerMode.name
            p[retentionKey(deck)] = next.retention
        }
    }

    /** Records a spaced-repetition answer; also counts toward today's goal for [deck]. */
    suspend fun record(deck: Deck, entryId: String, grade: Grade, today: Long): ReviewState = mutex.withLock {
        val current = loadedStates()
        val key = ReviewState.keyOf(deck, entryId)
        val updated = SrsScheduler.review(current[key], entryId, grade, today, deck, settings(deck).first().retention)
        val next = current + (key to updated)
        _states.value = next
        reviewStore.save(next)
        addActivity(deck, today)
        updated
    }

    /** Free-practice answers count toward the daily goal but don't touch the review schedule. */
    suspend fun recordPractice(deck: Deck, today: Long) = mutex.withLock { addActivity(deck, today) }

    suspend fun replaceAll(states: Map<String, ReviewState>, activity: ActivityLog) = mutex.withLock {
        _states.value = states
        _activity.value = activity
        reviewStore.save(states)
        activityStore.save(activity)
    }

    suspend fun loadedChoices(): StudyChoices = choices.first { it != null }!!

    /** Puts a word in or out of [deck]'s study. Its progress is kept either way. */
    suspend fun setStudied(deck: Deck, entryId: String, study: Boolean) = replaceChoices { it.with(deck, entryId, study) }

    suspend fun replaceChoices(transform: (StudyChoices) -> StudyChoices) = mutex.withLock {
        val next = transform(loadedChoices())
        _choices.value = next
        choicesStore.save(next)
    }

    suspend fun loadedStates(): Map<String, ReviewState> = states.first { it != null }!!

    suspend fun loadedActivity(): ActivityLog = activity.first { it != null }!!

    private suspend fun addActivity(deck: Deck, today: Long) {
        val next = loadedActivity().plus(deck, today)
        _activity.value = next
        activityStore.save(next)
    }

    // Bikol keeps the original key names so existing settings survive the upgrade.
    private fun newPerDayKey(deck: Deck): Preferences.Key<Int> = intPreferencesKey(prefixed(deck, "new_per_day"))
    private fun directionKey(deck: Deck) = stringPreferencesKey(prefixed(deck, "direction"))
    private fun sourceKey(deck: Deck) = stringPreferencesKey(prefixed(deck, "source"))
    private fun answerModeKey(deck: Deck) = stringPreferencesKey(prefixed(deck, "answer_mode"))
    private fun retentionKey(deck: Deck) = doublePreferencesKey(prefixed(deck, "retention"))
    private fun prefixed(deck: Deck, name: String) = if (deck == Deck.BIKOL) name else "${deck.code}_$name"
}
