package com.apkscode.neontranslate.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class VoiceSpeaker(
    context: Context,
    private val onStateChange: (speaking: Boolean, error: String?) -> Unit = { _, _ -> },
) {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var engine: TextToSpeech? = null
    private var ready = false
    private var failed = false
    private var pending: Pending? = null

    private data class Pending(val text: String, val tag: String, val rate: Float)

    fun speak(text: String, languageTag: String, rate: Float = 1.0f) {
        val value = text.trim()
        if (value.isEmpty()) return
        if (failed) {
            notify(false, "La voz del dispositivo no está disponible.")
            return
        }
        init()
        val item = Pending(value, languageTag, rate)
        if (ready) speakNow(item) else pending = item
    }

    private fun init() {
        if (engine != null) return
        engine = TextToSpeech(appContext) { status ->
            main.post {
                if (status == TextToSpeech.SUCCESS) {
                    ready = true
                    engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) = notify(true, null)
                        override fun onDone(utteranceId: String?) = notify(false, null)

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) =
                            notify(false, "No se pudo reproducir la voz.")

                        override fun onError(utteranceId: String?, errorCode: Int) =
                            notify(false, "No se pudo reproducir la voz.")
                    })
                    pending?.let {
                        pending = null
                        speakNow(it)
                    }
                } else {
                    failed = true
                    notify(false, "La voz del dispositivo no está disponible.")
                }
            }
        }
    }

    private fun speakNow(item: Pending) {
        val tts = engine ?: return
        val locale = Locale.forLanguageTag(item.tag.ifBlank { "en" })
        val availability = tts.isLanguageAvailable(locale)
        tts.language = if (
            availability == TextToSpeech.LANG_MISSING_DATA ||
            availability == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            val base = Locale.forLanguageTag(locale.language)
            if (tts.isLanguageAvailable(base) == TextToSpeech.LANG_NOT_SUPPORTED) {
                Locale.getDefault()
            } else {
                base
            }
        } else {
            locale
        }
        tts.setSpeechRate(item.rate.coerceIn(0.5f, 2.0f))
        val result = tts.speak(
            item.text,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "neontranslate-${System.nanoTime()}",
        )
        if (result != TextToSpeech.SUCCESS) {
            notify(false, "No se pudo reproducir la voz.")
        } else {
            notify(true, null)
        }
    }

    fun stop() {
        pending = null
        engine?.stop()
        notify(false, null)
    }

    fun shutdown() {
        pending = null
        engine?.stop()
        engine?.shutdown()
        engine = null
        ready = false
    }

    private fun notify(speaking: Boolean, error: String?) {
        main.post { onStateChange(speaking, error) }
    }
}
