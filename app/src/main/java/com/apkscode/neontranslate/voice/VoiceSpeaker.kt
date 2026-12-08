package com.apkscode.neontranslate.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

enum class VoiceFailure {
    ENGINE_UNAVAILABLE,
    PLAYBACK_FAILED,
}

data class VoiceOption(
    val name: String,
    val localeTag: String,
    val displayName: String,
    val quality: Int,
    val requiresNetwork: Boolean,
)

class VoiceSpeaker(
    context: Context,
    private val onStateChange: (speaking: Boolean, failure: VoiceFailure?) -> Unit = { _, _ -> },
) {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var engine: TextToSpeech? = null
    private var ready = false
    private var initializing = false
    private var pending: Pending? = null
    private val voiceRequesters = mutableListOf<(List<VoiceOption>) -> Unit>()

    private data class Pending(
        val text: String,
        val languageTag: String,
        val rate: Float,
        val pitch: Float,
        val voiceName: String?,
    )

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = notify(true, null)
        override fun onDone(utteranceId: String?) = notify(false, null)

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) =
            notify(false, VoiceFailure.PLAYBACK_FAILED)

        override fun onError(utteranceId: String?, errorCode: Int) =
            notify(false, VoiceFailure.PLAYBACK_FAILED)
    }

    fun speak(
        text: String,
        languageTag: String,
        rate: Float = 1.0f,
        pitch: Float = 1.0f,
        voiceName: String? = null,
    ) {
        val value = text.trim()
        if (value.isEmpty()) return
        val item = Pending(value, languageTag, rate, pitch, voiceName)
        if (ready) {
            speakNow(item)
        } else {
            pending = item
            init()
        }
    }

    private fun init() {
        if (ready || initializing) return
        initializing = true
        runCatching { engine?.shutdown() }
        engine = null
        engine = TextToSpeech(appContext) { status ->
            main.post { onInitResult(status) }
        }
    }

    private fun onInitResult(status: Int) {
        initializing = false
        val tts = engine
        if (status == TextToSpeech.SUCCESS && tts != null) {
            ready = true
            runCatching { tts.setOnUtteranceProgressListener(progressListener) }
            val queued = pending
            pending = null
            if (queued != null) speakNow(queued)
            deliverVoices()
        } else {
            ready = false
            pending = null
            runCatching { tts?.shutdown() }
            engine = null
            notify(false, VoiceFailure.ENGINE_UNAVAILABLE)
            deliverVoices()
        }
    }

    private fun speakNow(item: Pending) {
        val tts = engine
        if (tts == null) {
            notify(false, VoiceFailure.ENGINE_UNAVAILABLE)
            return
        }
        val requested = Locale.forLanguageTag(item.languageTag.ifBlank { "en" })
        val chosenVoice = item.voiceName
            ?.takeIf { it.isNotBlank() }
            ?.let { name -> runCatching { tts.voices?.firstOrNull { it.name == name } }.getOrNull() }

        if (chosenVoice != null) {
            runCatching { tts.voice = chosenVoice }
        } else {
            val availability = runCatching { tts.isLanguageAvailable(requested) }
                .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            val locale = if (
                availability == TextToSpeech.LANG_MISSING_DATA ||
                availability == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                val base = Locale.forLanguageTag(requested.language)
                val baseAvailability = runCatching { tts.isLanguageAvailable(base) }
                    .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                if (baseAvailability == TextToSpeech.LANG_NOT_SUPPORTED) {
                    Locale.getDefault()
                } else {
                    base
                }
            } else {
                requested
            }
            runCatching { tts.language = locale }
        }

        runCatching { tts.setSpeechRate(item.rate.coerceIn(0.5f, 2.0f)) }
        runCatching { tts.setPitch(item.pitch.coerceIn(0.5f, 2.0f)) }

        val utteranceId = "neontranslate-${System.nanoTime()}"
        val result = runCatching {
            tts.speak(item.text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }.getOrDefault(TextToSpeech.ERROR)

        if (result != TextToSpeech.SUCCESS) {
            notify(false, VoiceFailure.PLAYBACK_FAILED)
        } else {
            notify(true, null)
        }
    }

    fun loadVoices(callback: (List<VoiceOption>) -> Unit) {
        if (ready) {
            callback(voices())
            return
        }
        voiceRequesters += callback
        init()
    }

    private fun deliverVoices() {
        if (voiceRequesters.isEmpty()) return
        val list = if (ready) voices() else emptyList()
        val requesters = voiceRequesters.toList()
        voiceRequesters.clear()
        requesters.forEach { it(list) }
    }

    private fun voices(): List<VoiceOption> {
        val tts = engine ?: return emptyList()
        val all = runCatching { tts.voices }.getOrNull().orEmpty()
        return all.mapNotNull { voice ->
            val locale = voice.locale ?: return@mapNotNull null
            if (voice.name.isNullOrBlank() || voice.name.startsWith("...")) return@mapNotNull null
            VoiceOption(
                name = voice.name,
                localeTag = locale.toLanguageTag(),
                displayName = displayName(locale),
                quality = voice.quality,
                requiresNetwork = voice.isNetworkConnectionRequired,
            )
        }
            .distinctBy { it.name }
            .sortedWith(compareBy({ it.localeTag }, { -it.quality }, { it.name }))
    }

    private fun displayName(locale: Locale): String {
        val name = locale.getDisplayName(locale)
        return name.ifBlank { locale.toLanguageTag() }
    }

    fun stop() {
        pending = null
        runCatching { engine?.stop() }
        notify(false, null)
    }

    fun shutdown() {
        pending = null
        voiceRequesters.clear()
        runCatching { engine?.stop() }
        runCatching { engine?.shutdown() }
        engine = null
        ready = false
        initializing = false
    }

    private fun notify(speaking: Boolean, failure: VoiceFailure?) {
        main.post { onStateChange(speaking, failure) }
    }
}
