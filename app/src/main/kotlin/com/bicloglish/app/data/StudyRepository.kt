package com.bicloglish.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bicloglish.core.learn.FlashcardDirection
import com.bicloglish.core.study.Grade
import com.bicloglish.core.study.ReviewState
import com.bicloglish.core.study.SrsScheduler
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

/** Where new review cards come from. */
enum class NewCardSource(val label: String, val description: String) {
    SAVED_AND_STARTER("Saved + starter words", "Your saved and own words first, then the hand-picked starter list"),
    SAVED_ONLY("Only my words", "Only words you saved or added yourself"),
    ALL("Whole dictionary", "Starter list, then the rest of the dictionary"),
}

data class StudySettings(
    val newPerDay: Int = 10,
    val direction: FlashcardDirection = FlashcardDirection.ENGLISH_TO_BIKOL,
    val source: NewCardSource = NewCardSource.SAVED_AND_STARTER,
)

class StudyRepository(
    private val context: Context,
    private val store: ReviewStore,
    scope: CoroutineScope,
) {
    private val mutex = Mutex()
    private val _states = MutableStateFlow<Map<String, ReviewState>?>(null)

    /** Review state per entry id; null until loaded from disk. */
    val states: StateFlow<Map<String, ReviewState>?> = _states.asStateFlow()

    val settings: Flow<StudySettings> = context.studySettingsDataStore.data.map { p ->
        StudySettings(
            newPerDay = p[NEW_PER_DAY] ?: StudySettings().newPerDay,
            direction = p[DIRECTION]?.let { runCatching { FlashcardDirection.valueOf(it) }.getOrNull() }
                ?: StudySettings().direction,
            source = p[SOURCE]?.let { runCatching { NewCardSource.valueOf(it) }.getOrNull() } ?: StudySettings().source,
        )
    }

    init {
        scope.launch { _states.value = store.load() }
    }

    suspend fun record(entryId: String, grade: Grade, today: Long): ReviewState = mutex.withLock {
        val current = loadedStates()
        val updated = SrsScheduler.review(current[entryId], entryId, grade, today)
        val next = current + (entryId to updated)
        _states.value = next
        store.save(next)
        updated
    }

    suspend fun replaceAll(states: Map<String, ReviewState>) = mutex.withLock {
        _states.value = states
        store.save(states)
    }

    suspend fun updateSettings(transform: (StudySettings) -> StudySettings) {
        val next = transform(settings.first())
        context.studySettingsDataStore.edit { p ->
            p[NEW_PER_DAY] = next.newPerDay
            p[DIRECTION] = next.direction.name
            p[SOURCE] = next.source.name
        }
    }

    suspend fun loadedStates(): Map<String, ReviewState> = states.first { it != null }!!

    private companion object {
        val NEW_PER_DAY = intPreferencesKey("new_per_day")
        val DIRECTION = stringPreferencesKey("direction")
        val SOURCE = stringPreferencesKey("source")
    }
}
