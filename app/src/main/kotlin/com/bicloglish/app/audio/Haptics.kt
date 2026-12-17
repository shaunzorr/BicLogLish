package com.bicloglish.app.audio

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Crisp haptics. Uses composed primitives (API 30+) when the phone supports them, otherwise a
 * predefined effect (API 29+), otherwise a short one-shot pulse.
 */
enum class HapticPattern(
    /** Primitive id, intensity 0-1, delay in ms before it. */
    val primitives: List<Triple<Int, Float, Int>>,
    val predefined: Int,
    val fallbackMs: Long,
    val fallbackAmplitude: Int,
) {
    TICK(listOf(Triple(VibrationEffect.Composition.PRIMITIVE_TICK, 0.5f, 0)), VibrationEffect.EFFECT_TICK, 8, 60),
    LIGHT(listOf(Triple(VibrationEffect.Composition.PRIMITIVE_TICK, 0.25f, 0)), VibrationEffect.EFFECT_TICK, 5, 30),
    CLICK(listOf(Triple(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.7f, 0)), VibrationEffect.EFFECT_CLICK, 12, 120),
    SUCCESS(
        listOf(
            Triple(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.6f, 0),
            Triple(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.9f, 70),
        ),
        VibrationEffect.EFFECT_DOUBLE_CLICK, 25, 160,
    ),
    MISS(listOf(Triple(VibrationEffect.Composition.PRIMITIVE_THUD, 0.5f, 0)), VibrationEffect.EFFECT_HEAVY_CLICK, 30, 90),
    RISE(
        listOf(
            Triple(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.8f, 0),
            Triple(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, 30),
        ),
        VibrationEffect.EFFECT_HEAVY_CLICK, 40, 200,
    ),
    FANFARE(
        listOf(
            Triple(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE, 0.7f, 0),
            Triple(VibrationEffect.Composition.PRIMITIVE_THUD, 1f, 40),
            Triple(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.8f, 120),
            Triple(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, 90),
        ),
        VibrationEffect.EFFECT_HEAVY_CLICK, 120, 255,
    ),
    THUD(listOf(Triple(VibrationEffect.Composition.PRIMITIVE_THUD, 0.8f, 0)), VibrationEffect.EFFECT_HEAVY_CLICK, 20, 200),
    BOOM(
        listOf(
            Triple(VibrationEffect.Composition.PRIMITIVE_THUD, 1f, 0),
            Triple(VibrationEffect.Composition.PRIMITIVE_SPIN, 0.6f, 60),
            Triple(VibrationEffect.Composition.PRIMITIVE_TICK, 0.8f, 80),
            Triple(VibrationEffect.Composition.PRIMITIVE_TICK, 0.6f, 60),
            Triple(VibrationEffect.Composition.PRIMITIVE_TICK, 0.4f, 60),
        ),
        VibrationEffect.EFFECT_HEAVY_CLICK, 90, 255,
    ),
}

class Haptics(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Vibrator::class.java)
    }

    private val supported = mutableMapOf<HapticPattern, Boolean>()

    fun play(pattern: HapticPattern) {
        val v = vibrator?.takeIf { it.hasVibrator() } ?: return
        runCatching { v.vibrate(effectFor(v, pattern)) }
    }

    private fun effectFor(v: Vibrator, pattern: HapticPattern): VibrationEffect {
        if (Build.VERSION.SDK_INT >= 30 && supported.getOrPut(pattern) { primitivesSupported(v, pattern) }) {
            val composition = VibrationEffect.startComposition()
            pattern.primitives.forEach { (id, scale, delay) -> composition.addPrimitive(id, scale, delay) }
            return composition.compose()
        }
        if (Build.VERSION.SDK_INT >= 29) return VibrationEffect.createPredefined(pattern.predefined)
        return VibrationEffect.createOneShot(pattern.fallbackMs, pattern.fallbackAmplitude)
    }

    private fun primitivesSupported(v: Vibrator, pattern: HapticPattern): Boolean {
        if (Build.VERSION.SDK_INT < 30) return false
        val ids = pattern.primitives.map { it.first }.distinct().toIntArray()
        // LOW_TICK, THUD and SPIN arrived in API 31.
        if (Build.VERSION.SDK_INT < 31 && ids.any { it == VibrationEffect.Composition.PRIMITIVE_THUD || it == VibrationEffect.Composition.PRIMITIVE_SPIN }) {
            return false
        }
        return v.areAllPrimitivesSupported(*ids)
    }
}
