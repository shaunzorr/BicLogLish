package com.bicloglish.app.game

import android.content.Context
import com.bicloglish.core.game.PlayerProfile
import com.bicloglish.core.game.PlayerProfileCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** Persists the player profile (XP, achievements, quests...) as text in app-private storage. */
class GameStore(context: Context) {
    private val file = File(context.filesDir, "game_profile.txt")
    private val mutex = Mutex()

    suspend fun load(): PlayerProfile = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (file.exists()) runCatching { PlayerProfileCodec.decode(file.readText()) }.getOrDefault(PlayerProfile())
            else PlayerProfile()
        }
    }

    suspend fun save(profile: PlayerProfile) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(PlayerProfileCodec.encode(profile))
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        }
    }
}
