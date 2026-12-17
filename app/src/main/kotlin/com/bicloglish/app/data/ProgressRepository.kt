package com.bicloglish.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bicloglish.app.game.GameRepository
import com.bicloglish.core.game.StreakShields
import com.bicloglish.core.progress.StreakCalculator
import com.bicloglish.core.progress.StreakGoal
import com.bicloglish.core.progress.StreakStats
import com.bicloglish.core.study.Deck
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.LocalDate

private val Context.goalsDataStore by preferencesDataStore(name = "goals")

/** Daily goals per language and the streaks computed from study activity. */
class ProgressRepository(
    private val context: Context,
    private val study: StudyRepository,
    private val game: GameRepository,
) {

    fun goal(deck: Deck): Flow<StreakGoal> = context.goalsDataStore.data.map { p ->
        StreakGoal(
            dailyTarget = p[targetKey(deck)] ?: DEFAULT_TARGET,
            restDays = p[restKey(deck)].orEmpty().split(',')
                .mapNotNull { it.toIntOrNull()?.takeIf { v -> v in 1..7 }?.let(DayOfWeek::of) }.toSet(),
        )
    }

    suspend fun updateGoal(deck: Deck, transform: (StreakGoal) -> StreakGoal) {
        val next = transform(goal(deck).first())
        context.goalsDataStore.edit { p ->
            p[targetKey(deck)] = next.dailyTarget.coerceIn(1, 500)
            p[restKey(deck)] = next.restDays.sorted().joinToString(",") { it.value.toString() }
        }
    }

    fun stats(deck: Deck): Flow<StreakStats> =
        combine(study.activity.filterNotNull(), goal(deck), game.profile.filterNotNull()) { activity, goal, profile ->
            StreakCalculator.compute(activity.countsFor(deck), goal, LocalDate.now().toEpochDay(), shielded = profile.shielded(deck))
        }

    /** Spends streak shields on yesterday's (or a short run of) missed days, if that saves a streak. */
    suspend fun reconcileShields() {
        val activity = study.loadedActivity()
        for (deck in Deck.entries) {
            val profile = game.loaded()
            val days = StreakShields.daysToShield(
                activity.countsFor(deck), goal(deck).first(), LocalDate.now().toEpochDay(), profile.shielded(deck), profile.shields,
            )
            game.spendShields(deck, days)
        }
    }

    suspend fun currentStats(deck: Deck): StreakStats = stats(deck).first()

    private fun targetKey(deck: Deck) = intPreferencesKey("${deck.code}_target")
    private fun restKey(deck: Deck) = stringPreferencesKey("${deck.code}_rest_days")

    private companion object {
        const val DEFAULT_TARGET = 10
    }
}
