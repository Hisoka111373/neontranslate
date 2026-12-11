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
    LANGUAGE_UNAVAILABLE,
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
    private var neural: KokoroSpeaker? = null
    private val voiceRequesters = mutableListOf<(List<VoiceOption>) -> Unit>()

    private data class Pending(
        val text: String,
        val languageTag: String,
        val rate: Float,
        val pitch: Float,
        val voiceName: String?,
        val retried: Boolean = false,
    )

    @Volatile private var lastUtterance: String? = null

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = notify(true, null)

        // El texto se manda en varias partes: solo la última termina la reproducción.
        override fun onDone(utteranceId: String?) {
            if (utteranceId == lastUtterance) notify(false, null)
        }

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
        if (tryNeural(item)) return
        speakWithSystem(item)
    }

    /**
     * Usa la voz neuronal Kokoro si está instalada, activada y cubre el idioma,
     * o si el usuario eligió una voz neuronal concreta. Si falla, cae al sistema.
     */
    private fun tryNeural(item: Pending): Boolean {
        val explicitNeural = item.voiceName?.startsWith(VoiceModels.NEURAL_PREFIX) == true
        if (!explicitNeural && item.voiceName?.isNotBlank() == true) return false
        if (!VoiceModels.isInstalled(appContext) || !VoiceModels.enabled(appContext)) return false
        val kawaii = VoiceModels.kawaiiEnabled(appContext)
        var chosen = VoiceModels.voiceById(VoiceModels.neuralVoiceId(item.voiceName))
        // Una voz elegida para otro idioma leía el texto con acento y palabras
        // equivocadas: solo se respeta si coincide con el idioma que se va a leer.
        val wanted = item.languageTag.trim().substringBefore('-').substringBefore('_').lowercase()
        if (chosen != null && chosen.language != wanted) chosen = null
        if (chosen == null && !VoiceModels.supports(item.languageTag)) return false
        if (chosen == null && kawaii) chosen = VoiceModels.kawaiiVoiceFor(item.languageTag)
        val speaker = neural ?: KokoroSpeaker(appContext, onStateChange).also { neural = it }
        speaker.speak(
            text = item.text,
            languageTag = item.languageTag,
            rate = item.rate,
            pitch = item.pitch,
            voiceId = chosen?.id,
            onLoadFailed = { speakWithSystem(item) },
        )
        return true
    }

    private fun speakWithSystem(item: Pending) {
        val tts = engine
        if (tts == null) {
            notify(false, VoiceFailure.ENGINE_UNAVAILABLE)
            return
        }
        val requested = Locale.forLanguageTag(item.languageTag.ifBlank { "en" })
        val requestedVoice = item.voiceName
            ?.takeIf { it.isNotBlank() }
            ?.let { name -> runCatching { tts.voices?.firstOrNull { it.name == name } }.getOrNull() }
        // Solo respetamos la voz elegida si pertenece al idioma que vamos a leer;
        // si no, el motor leía el texto con la voz del idioma anterior.
        val chosenVoice = requestedVoice?.takeIf { voice ->
            voice.locale?.language?.equals(requested.language, ignoreCase = true) == true
        }

        val locale = if (chosenVoice?.locale != null) {
            chosenVoice.locale
        } else {
            resolveLocale(tts, requested)
        }
        val langResult = runCatching { tts.setLanguage(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            // Sin datos de voz para este idioma el motor se queda callado: avisamos en vez de fallar en silencio.
            notify(false, VoiceFailure.LANGUAGE_UNAVAILABLE)
            return
        }
        if (chosenVoice != null) {
            runCatching { tts.voice = chosenVoice }
        } else {
            bestVoice(tts, locale)?.let { runCatching { tts.voice = it } }
        }

        val kawaii = VoiceModels.kawaiiEnabled(appContext)
        runCatching { tts.setSpeechRate(item.rate.coerceIn(0.5f, 2.0f)) }
        runCatching { tts.setPitch((if (kawaii) maxOf(item.pitch, 1.3f) else item.pitch).coerceIn(0.5f, 2.0f)) }

        // El motor rechaza textos largos: se envían por partes en cola.
        val limit = runCatching { TextToSpeech.getMaxSpeechInputLength() }.getOrDefault(3000)
        val parts = SpeechText.split(item.text, minOf(limit - 50, 600).coerceAtLeast(100))
        if (parts.isEmpty()) return
        val batch = System.nanoTime()
        var result = TextToSpeech.SUCCESS
        parts.forEachIndexed { index, part ->
            val id = "neontranslate-$batch-$index"
            if (index == parts.lastIndex) lastUtterance = id
            val mode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val r = runCatching { tts.speak(part, mode, null, id) }.getOrDefault(TextToSpeech.ERROR)
            if (r != TextToSpeech.SUCCESS) result = r
        }

        if (result != TextToSpeech.SUCCESS) {
            // El motor pudo haber muerto en segundo plano: lo reiniciamos una vez.
            if (!item.retried) {
                runCatching { tts.shutdown() }
                engine = null
                ready = false
                pending = item.copy(retried = true)
                init()
            } else {
                notify(false, VoiceFailure.PLAYBACK_FAILED)
            }
        } else {
            notify(true, null)
        }
    }

    private fun resolveLocale(tts: TextToSpeech, requested: Locale): Locale {
        val availability = runCatching { tts.isLanguageAvailable(requested) }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (availability >= TextToSpeech.LANG_AVAILABLE) return requested
        val base = Locale.forLanguageTag(requested.language)
        val baseAvailability = runCatching { tts.isLanguageAvailable(base) }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (baseAvailability >= TextToSpeech.LANG_AVAILABLE) return base
        // Datos pendientes de instalar: pedimos el idioma exacto igualmente para
        // que el motor lo descargue o lo rechace, en lugar de leerlo en otro idioma.
        if (availability == TextToSpeech.LANG_MISSING_DATA) return requested
        if (baseAvailability == TextToSpeech.LANG_MISSING_DATA) return base
        return Locale.getDefault()
    }

    private fun bestVoice(tts: TextToSpeech, locale: Locale): android.speech.tts.Voice? {
        val language = locale.language
        return runCatching {
            tts.voices
                ?.asSequence()
                ?.filter { voice ->
                    voice.name?.startsWith("...") != true &&
                        voice.locale?.language?.equals(language, ignoreCase = true) == true
                }
                ?.sortedWith(
                    compareBy(
                        { it.isNetworkConnectionRequired },
                        { -it.quality },
                        { it.name },
                    ),
                )
                ?.firstOrNull()
        }.getOrNull()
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
        neural?.stop()
        runCatching { engine?.stop() }
        notify(false, null)
    }

    fun shutdown() {
        pending = null
        voiceRequesters.clear()
        neural?.shutdown()
        neural = null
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
