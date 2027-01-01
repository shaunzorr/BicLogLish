package com.bicloglish.app.audio

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import com.bicloglish.core.model.Language
import java.text.Normalizer
import java.util.Locale

/**
 * Reads Tagalog and English aloud with the phone's text-to-speech engine. Bikol has no voice anywhere,
 * so it's never offered. The engine starts on first use; a request made while it starts plays once ready.
 */
class Speaker(context: Context) {
    private val appContext = context.applicationContext

    private enum class State { IDLE, STARTING, READY, FAILED }

    private var state = State.IDLE
    private var tts: TextToSpeech? = null
    private var pending: Request? = null
    private val locales = mutableMapOf<Language, Locale?>()

    private class Request(val text: String, val language: Language, val rate: Float, val onNoVoice: () -> Unit)

    fun canSpeak(language: Language): Boolean = language != Language.BIKOL

    /** Calls [onNoVoice] when the phone has no voice for [language] (or no speech engine at all). */
    fun speak(text: String, language: Language, rate: Float = SPEECH_RATE, onNoVoice: () -> Unit) {
        if (!canSpeak(language) || text.isBlank()) return
        val request = Request(text, language, rate, onNoVoice)
        when (state) {
            State.READY -> play(request)
            State.STARTING -> pending = request
            State.FAILED -> onNoVoice()
            State.IDLE -> {
                state = State.STARTING
                pending = request
                tts = TextToSpeech(appContext) { status ->
                    state = if (status == TextToSpeech.SUCCESS) State.READY else State.FAILED
                    val next = pending
                    pending = null
                    if (next != null) {
                        if (state == State.READY) play(next) else next.onNoVoice()
                    }
                }
            }
        }
    }

    /** Opens the engine's "install voice data" screen, if the phone has one. */
    fun openVoiceInstall() {
        try {
            appContext.startActivity(
                Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (_: ActivityNotFoundException) {
            // No engine offers it; the caller's message tells the user where to look.
        }
    }

    private fun play(request: Request) {
        val engine = tts ?: return request.onNoVoice()
        val locale = locales.getOrPut(request.language) { pickLocale(engine, request.language) }
            ?: return request.onNoVoice()
        engine.language = locale
        engine.setSpeechRate(request.rate)
        engine.speak(spoken(request.text), TextToSpeech.QUEUE_FLUSH, null, "bicloglish")
    }

    private fun pickLocale(engine: TextToSpeech, language: Language): Locale? {
        val candidates = when (language) {
            Language.TAGALOG -> listOf(Locale("fil", "PH"), Locale("fil"), Locale("tl", "PH"), Locale("tl"))
            Language.ENGLISH -> listOf(Locale.US, Locale.UK, Locale.ENGLISH)
            Language.BIKOL -> emptyList()
        }
        return candidates.firstOrNull { engine.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE }
    }

    companion object {
        /** A little slower than normal: easier to catch every sound while learning. */
        const val SPEECH_RATE = 0.85f
        /** For a second listen, when it went by too fast. */
        const val SLOW_RATE = 0.5f
        private val parenthetical = Regex("""\([^)]*\)""")
        private val combiningMarks = Regex("\\p{Mn}+")

        /** "Mo / Iyo (yours)" -> "Mo"; stress marks removed so engines don't spell them out. */
        fun spoken(text: String): String {
            val first = text.replace(parenthetical, " ").split('/', ';').first().trim().trimEnd('…')
            return Normalizer.normalize(first, Normalizer.Form.NFD).replace(combiningMarks, "")
        }
    }
}
