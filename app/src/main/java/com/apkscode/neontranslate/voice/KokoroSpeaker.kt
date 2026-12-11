package com.apkscode.neontranslate.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.PlaybackParams
import android.os.Handler
import android.os.Looper
import com.google.mediapipe.tasks.audio.texttospeech.SynthesisOptions
import com.google.mediapipe.tasks.audio.texttospeech.TextToSpeech as MpTextToSpeech
import com.google.mediapipe.tasks.audio.texttospeech.TextToSpeechOptions
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Texto a voz neuronal con Kokoro-82M empaquetado para MediaPipe. El modelo se
 * descarga aparte (ver [VoiceModels]); aquí solo se carga desde disco cuando ya
 * existe y se sintetiza en el dispositivo.
 */
class KokoroSpeaker(
    context: Context,
    private val onStateChange: (speaking: Boolean, failure: VoiceFailure?) -> Unit,
) {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var engine: MpTextToSpeech? = null
    private var track: AudioTrack? = null
    private var trackRate: Int = 24_000
    private var job: Job? = null
    @Volatile private var generation = 0

    fun isReady(context: Context = appContext): Boolean = VoiceModels.isInstalled(context)

    fun supports(languageTag: String): Boolean = VoiceModels.voiceFor(languageTag) != null

    fun speak(
        text: String,
        languageTag: String,
        rate: Float,
        pitch: Float,
        voiceId: String? = null,
        onLoadFailed: () -> Unit,
    ) {
        val value = text.trim()
        if (value.isEmpty()) return
        val voice = VoiceModels.voiceById(voiceId) ?: VoiceModels.defaultVoiceFor(languageTag) ?: return
        // Corta de inmediato lo anterior: así el job viejo no puede liberar el
        // AudioTrack del nuevo ni avisar "terminó" cuando ya empezó otra frase.
        val mine = ++generation
        job?.cancel()
        runCatching { engine?.cancel() }
        releaseTrack()
        job = scope.launch {
            var started = false
            var frames = 0L
            var fallback = false
            var playbackFailed = false
            try {
                val tts = ensureEngine()
                val options = SynthesisOptions(voiceId = voice.id, locale = voice.locale)
                // Frases cortas: el modelo se queda mudo o falla con textos largos.
                for (piece in SpeechText.split(value, 180)) {
                    tts.synthesizeStream(piece, options).collect { chunk ->
                        if (!isActive || mine != generation) throw CancellationException()
                        val samples = chunk.samples
                        if (samples.isEmpty()) return@collect
                        val player = ensureTrack(chunk.sampleRateHz, rate, pitch)
                        if (!started) {
                            started = true
                            notify(true, null)
                        }
                        var offset = 0
                        while (offset < samples.size && isActive && mine == generation) {
                            val written = player.write(
                                samples,
                                offset,
                                samples.size - offset,
                                AudioTrack.WRITE_BLOCKING,
                            )
                            if (written <= 0) break
                            offset += written
                            frames += written.toLong()
                        }
                    }
                }
                if (started) {
                    drain(frames, rate)
                } else {
                    fallback = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (started) playbackFailed = true else fallback = true
            } finally {
                if (mine == generation) {
                    releaseTrack()
                    if (fallback) {
                        resetEngine()
                        main.post { onLoadFailed() }
                    } else if (started) {
                        notify(false, if (playbackFailed) VoiceFailure.PLAYBACK_FAILED else null)
                    }
                }
            }
        }
    }

    /**
     * Espera a que el AudioTrack reproduzca lo que queda en su búfer antes de
     * liberarlo; si no, el final (o todo el audio) se corta en silencio.
     */
    private suspend fun drain(frames: Long, rate: Float) {
        val player = track ?: return
        val minimumMs = (frames.toDouble() / trackRate * 1000.0 / rate.coerceAtLeast(0.1f)).toLong()
        val deadline = System.currentTimeMillis() + minimumMs + 3_000L
        while (currentCoroutineContext().isActive && System.currentTimeMillis() < deadline) {
            val head = runCatching { player.playbackHeadPosition.toLong() }.getOrDefault(0L)
            if (head >= frames) break
            delay(20)
        }
    }

    private fun ensureEngine(): MpTextToSpeech {
        engine?.let { return it }
        val file = VoiceModels.fileFor(appContext)
        if (!file.isFile) throw IllegalStateException("La voz neuronal no está instalada.")
        val options = TextToSpeechOptions(
            baseOptions = BaseOptions.builder()
                .setModelAssetPath(file.absolutePath)
                .setDelegate(Delegate.CPU)
                .build(),
            defaultVoiceId = "af_heart",
            speakingRate = 1.0f,
            cacheDir = appContext.cacheDir.absolutePath,
        )
        return MpTextToSpeech.create(options).also { engine = it }
    }

    private fun resetEngine() {
        val current = engine ?: return
        engine = null
        runCatching { current.cancel() }
        runCatching { current.close() }
    }

    private fun ensureTrack(sampleRate: Int, rate: Float, pitch: Float): AudioTrack {
        track?.let { return it }
        val rateHz = if (sampleRate > 0) sampleRate else 24_000
        val minBuffer = AudioTrack.getMinBufferSize(
            rateHz,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_FLOAT,
        )
        val buffer = if (minBuffer > 0) maxOf(minBuffer * 2, rateHz) else rateHz * 2
        val player = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setSampleRate(rateHz)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(buffer)
            .build()
        if (player.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { player.release() }
            throw IllegalStateException("No se pudo inicializar el audio.")
        }
        track = player
        trackRate = rateHz
        player.play()
        if (rate != 1.0f || pitch != 1.0f) {
            runCatching {
                player.playbackParams = PlaybackParams()
                    .setSpeed(rate.coerceIn(0.5f, 2.0f))
                    .setPitch(pitch.coerceIn(0.5f, 2.0f))
            }
        }
        return player
    }

    private fun releaseTrack() {
        val player = track ?: return
        track = null
        runCatching { player.pause() }
        runCatching { player.flush() }
        runCatching { player.stop() }
        runCatching { player.release() }
    }

    fun stop() {
        generation++
        job?.cancel()
        job = null
        runCatching { engine?.cancel() }
        releaseTrack()
        notify(false, null)
    }

    fun shutdown() {
        generation++
        job?.cancel()
        job = null
        runCatching { engine?.cancel() }
        runCatching { engine?.close() }
        engine = null
        releaseTrack()
        scope.cancel()
    }

    private fun notify(speaking: Boolean, failure: VoiceFailure?) {
        main.post { onStateChange(speaking, failure) }
    }
}
