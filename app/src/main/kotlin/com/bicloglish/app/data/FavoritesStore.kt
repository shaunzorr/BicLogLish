package com.bicloglish.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.favoritesDataStore by preferencesDataStore(name = "favorites")

class FavoritesStore(private val context: Context) {
    private val key = stringSetPreferencesKey("favorite_ids")

    val favoriteIds: Flow<Set<String>> = context.favoritesDataStore.data.map { it[key].orEmpty() }

    suspend fun toggle(id: String) {
        context.favoritesDataStore.edit { prefs ->
            val current = prefs[key].orEmpty()
            prefs[key] = if (id in current) current - id else current + id
        }
    }

    suspend fun setAll(ids: Set<String>) {
        context.favoritesDataStore.edit { prefs -> prefs[key] = ids }
    }

    suspend fun remove(id: String) {
        context.favoritesDataStore.edit { prefs -> prefs[key] = prefs[key].orEmpty() - id }
    }
}
