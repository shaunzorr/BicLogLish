package com.bicloglish.app.game

import com.bicloglish.core.game.AnswerEvent
import com.bicloglish.core.game.GameEngine
import com.bicloglish.core.game.GameOutcome
import com.bicloglish.core.game.GameReward
import com.bicloglish.core.game.PlayerProfile
import com.bicloglish.core.game.SessionRun
import com.bicloglish.core.study.Deck
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalTime

/**
 * Owns the player profile and the current sitting. Every change goes through [GameEngine]; whatever it
 * says to celebrate is broadcast on [rewards] for the UI's effects layer.
 */
class GameRepository(private val store: GameStore, scope: CoroutineScope) {
    private val mutex = Mutex()
    private val _profile = MutableStateFlow<PlayerProfile?>(null)
    private val _run = MutableStateFlow<SessionRun?>(null)
    private val _rewards = MutableSharedFlow<GameReward>(extraBufferCapacity = 64)

    /** Null until loaded from disk. */
    val profile: StateFlow<PlayerProfile?> = _profile.asStateFlow()

    /** The sitting in progress (combo, tallies), if any. */
    val run: StateFlow<SessionRun?> = _run.asStateFlow()

    val rewards: SharedFlow<GameReward> = _rewards.asSharedFlow()

    init {
        scope.launch { _profile.value = store.load() }
    }

    suspend fun loaded(): PlayerProfile = profile.first { it != null }!!

    suspend fun startRun(deck: Deck, practice: Boolean) = mutex.withLock {
        _run.value = GameEngine.startRun(loaded(), deck, practice)
    }

    /** Leaves a sitting without the completion bonus; what was earned stays earned. */
    fun abandonRun() {
        _run.value = null
    }

    suspend fun answer(event: AnswerEvent) = mutex.withLock {
        val profile = loaded()
        val run = _run.value?.takeIf { it.deck == event.deck && it.practice == event.practice }
            ?: GameEngine.startRun(profile, event.deck, event.practice)
        val outcome = GameEngine.answer(profile, run, event)
        _run.value = outcome.run
        apply(outcome)
    }

    /** Ends the sitting, awarding the completion bonuses. Returns the final tallies. */
    suspend fun finishRun(): SessionRun? = mutex.withLock {
        val run = _run.value ?: return@withLock null
        val outcome = GameEngine.finishRun(loaded(), run, today(), LocalTime.now().hour)
        apply(outcome)
        _run.value = null
        outcome.run
    }

    suspend fun openChest(): GameOutcome = mutex.withLock {
        GameEngine.openChest(loaded(), today()).also { save(it.profile); emit(it.rewards) }
    }

    suspend fun spendShields(deck: Deck, days: Set<Long>) = mutex.withLock {
        if (days.isNotEmpty()) save(GameEngine.spendShields(loaded(), deck, days))
    }

    /** Replaces the profile, e.g. after restoring a backup. */
    suspend fun replace(profile: PlayerProfile) = mutex.withLock { save(profile) }

    private suspend fun apply(outcome: GameOutcome) {
        save(outcome.profile)
        emit(outcome.rewards)
    }

    private suspend fun save(profile: PlayerProfile) {
        _profile.value = profile
        store.save(profile)
    }

    private fun emit(rewards: List<GameReward>) = rewards.forEach { _rewards.tryEmit(it) }

    private fun today() = LocalDate.now().toEpochDay()
}
