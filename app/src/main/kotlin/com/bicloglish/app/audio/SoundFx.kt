package com.bicloglish.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.annotation.RawRes
import com.bicloglish.app.R

/** The game's sound effects (synthesised by tools/sfx/synth_sfx.py). */
enum class Sfx(@RawRes val res: Int, val volume: Float = 1f) {
    CORRECT(R.raw.sfx_correct, 0.8f),
    TYPED_CORRECT(R.raw.sfx_typed_correct, 0.8f),
    WRONG(R.raw.sfx_wrong, 0.7f),
    COMBO(R.raw.sfx_combo),
    COMBO_BREAK(R.raw.sfx_combo_break, 0.7f),
    TICK(R.raw.sfx_tick, 0.5f),
    ORB(R.raw.sfx_orb, 0.45f),
    LEVEL_UP(R.raw.sfx_level_up),
    ACHIEVEMENT(R.raw.sfx_achievement),
    CHEST_SHAKE(R.raw.sfx_chest_shake),
    CHEST_OPEN(R.raw.sfx_chest_open),
    GOAL(R.raw.sfx_goal),
    QUEST(R.raw.sfx_quest, 0.9f),
    TAP(R.raw.sfx_tap, 0.6f),
    FLIP(R.raw.sfx_flip, 0.6f),
    IGNITE(R.raw.sfx_ignite),
    WHOOSH(R.raw.sfx_whoosh, 0.6f),
}

/** Low-latency playback through SoundPool. Sounds load in the background when the app starts. */
class SoundFx(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(10)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()
    private val ids: Map<Sfx, Int> = Sfx.entries.associateWith { pool.load(context.applicationContext, it.res, 1) }

    /** [rate] shifts pitch (0.5-2.0): used to climb a scale as a combo grows. */
    fun play(sfx: Sfx, rate: Float = 1f, volume: Float = 1f) {
        val id = ids[sfx] ?: return
        val v = (sfx.volume * volume).coerceIn(0f, 1f)
        pool.play(id, v, v, 1, 0, rate.coerceIn(0.5f, 2f))
    }
}
