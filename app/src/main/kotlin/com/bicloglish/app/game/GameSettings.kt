package com.bicloglish.app.game

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.gameSettingsDataStore by preferencesDataStore(name = "game_settings")

/** Feedback switches: sound effects, vibration, and lighter visual effects. */
data class GameSettings(
    val sound: Boolean = true,
    val haptics: Boolean = true,
    val reducedEffects: Boolean = false,
)

class GameSettingsRepository(private val context: Context) {
    val settings: Flow<GameSettings> = context.gameSettingsDataStore.data.map { p ->
        GameSettings(
            sound = p[SOUND] ?: true,
            haptics = p[HAPTICS] ?: true,
            reducedEffects = p[REDUCED] ?: false,
        )
    }

    suspend fun update(transform: (GameSettings) -> GameSettings) {
        val next = transform(settings.first())
        context.gameSettingsDataStore.edit { p ->
            p[SOUND] = next.sound
            p[HAPTICS] = next.haptics
            p[REDUCED] = next.reducedEffects
        }
    }

    private companion object {
        val SOUND = booleanPreferencesKey("sound")
        val HAPTICS = booleanPreferencesKey("haptics")
        val REDUCED = booleanPreferencesKey("reduced_effects")
    }
}
