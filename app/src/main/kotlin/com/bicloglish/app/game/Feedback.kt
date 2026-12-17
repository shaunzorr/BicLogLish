package com.bicloglish.app.game

import com.bicloglish.app.audio.HapticPattern
import com.bicloglish.app.audio.Haptics
import com.bicloglish.app.audio.Sfx
import com.bicloglish.app.audio.SoundFx
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** A moment of feedback: a sound plus a matching haptic. */
enum class Cue(val sfx: Sfx?, val haptic: HapticPattern?) {
    CORRECT(Sfx.CORRECT, HapticPattern.TICK),
    TYPED_CORRECT(Sfx.TYPED_CORRECT, HapticPattern.SUCCESS),
    WRONG(Sfx.WRONG, HapticPattern.MISS),
    COMBO(Sfx.COMBO, HapticPattern.RISE),
    COMBO_BREAK(Sfx.COMBO_BREAK, HapticPattern.THUD),
    TICK(Sfx.TICK, null),
    ORB(Sfx.ORB, HapticPattern.LIGHT),
    LEVEL_UP(Sfx.LEVEL_UP, HapticPattern.FANFARE),
    ACHIEVEMENT(Sfx.ACHIEVEMENT, HapticPattern.RISE),
    CHEST_SHAKE(Sfx.CHEST_SHAKE, HapticPattern.THUD),
    CHEST_OPEN(Sfx.CHEST_OPEN, HapticPattern.BOOM),
    GOAL(Sfx.GOAL, HapticPattern.FANFARE),
    QUEST(Sfx.QUEST, HapticPattern.SUCCESS),
    TAP(Sfx.TAP, HapticPattern.TICK),
    FLIP(Sfx.FLIP, HapticPattern.LIGHT),
    IGNITE(Sfx.IGNITE, HapticPattern.RISE),
    WHOOSH(Sfx.WHOOSH, null),
}

/** Plays [Cue]s, respecting the sound and vibration switches. */
class Feedback(
    private val sound: SoundFx,
    private val haptics: Haptics,
    settingsRepository: GameSettingsRepository,
    scope: CoroutineScope,
) {
    val settings: StateFlow<GameSettings> =
        settingsRepository.settings.stateIn(scope, SharingStarted.Eagerly, GameSettings())

    fun play(cue: Cue, rate: Float = 1f, volume: Float = 1f) {
        val s = settings.value
        if (s.sound) cue.sfx?.let { sound.play(it, rate, volume) }
        if (s.haptics) cue.haptic?.let { haptics.play(it) }
    }

    /** The correct-answer chime climbs a pentatonic scale as the combo grows. */
    fun correct(combo: Int) = play(Cue.CORRECT, rate = comboRate(combo))

    companion object {
        private val PENTATONIC = floatArrayOf(0.749f, 0.841f, 1f, 1.122f, 1.26f, 1.498f, 1.682f, 2f)

        fun comboRate(combo: Int): Float = PENTATONIC[(combo - 1).coerceIn(0, PENTATONIC.lastIndex)]
    }
}
