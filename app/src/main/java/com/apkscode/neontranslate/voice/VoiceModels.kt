package com.apkscode.neontranslate.voice

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class VoiceModelInfo(
    val id: String,
    val name: String,
    val fileName: String,
    val url: String,
    val sizeBytes: Long,
    val description: String,
    val languages: Set<String>,
)

/** Una voz concreta del modelo neuronal (54 en Kokoro). */
data class NeuralVoice(
    val id: String,
    val locale: String,
    val language: String,
)

object VoiceModels {

    const val PREFS = "neontranslate"
    const val KEY_NEURAL_ENABLED = "neural_enabled"
    const val NEURAL_PREFIX = "neural:"

    val kokoro = VoiceModelInfo(
        id = "kokoro-82m",
        name = "Kokoro 82M",
        fileName = "kokoro_int8_fp16.litertlm",
        url = "https://huggingface.co/litert-community/Kokoro-82M/resolve/main/kokoro_int8_fp16.litertlm",
        sizeBytes = 294_750_530L,
        description = "54 voces neuronales en 9 idiomas/dialectos, sin conexión.",
        languages = setOf("en", "es", "fr", "it", "pt", "hi", "zh", "ja"),
    )

    /**
     * Todas las voces incluidas en Kokoro. El primer elemento de cada idioma es
     * la voz predeterminada. Locales exactos que entiende `SynthesisOptions`.
     */
    val allVoices: List<NeuralVoice> = listOf(
        NeuralVoice("af_heart", "en-US", "en"),
        NeuralVoice("af_alloy", "en-US", "en"),
        NeuralVoice("af_aoede", "en-US", "en"),
        NeuralVoice("af_bella", "en-US", "en"),
        NeuralVoice("af_jessica", "en-US", "en"),
        NeuralVoice("af_kore", "en-US", "en"),
        NeuralVoice("af_nicole", "en-US", "en"),
        NeuralVoice("af_nova", "en-US", "en"),
        NeuralVoice("af_river", "en-US", "en"),
        NeuralVoice("af_sarah", "en-US", "en"),
        NeuralVoice("af_sky", "en-US", "en"),
        NeuralVoice("am_adam", "en-US", "en"),
        NeuralVoice("am_echo", "en-US", "en"),
        NeuralVoice("am_eric", "en-US", "en"),
        NeuralVoice("am_fenrir", "en-US", "en"),
        NeuralVoice("am_liam", "en-US", "en"),
        NeuralVoice("am_michael", "en-US", "en"),
        NeuralVoice("am_onyx", "en-US", "en"),
        NeuralVoice("am_puck", "en-US", "en"),
        NeuralVoice("am_santa", "en-US", "en"),
        NeuralVoice("bf_emma", "en-GB", "en"),
        NeuralVoice("bf_alice", "en-GB", "en"),
        NeuralVoice("bf_isabella", "en-GB", "en"),
        NeuralVoice("bf_lily", "en-GB", "en"),
        NeuralVoice("bm_daniel", "en-GB", "en"),
        NeuralVoice("bm_fable", "en-GB", "en"),
        NeuralVoice("bm_george", "en-GB", "en"),
        NeuralVoice("bm_lewis", "en-GB", "en"),
        NeuralVoice("ef_dora", "es", "es"),
        NeuralVoice("em_alex", "es", "es"),
        NeuralVoice("em_santa", "es", "es"),
        NeuralVoice("ff_siwis", "fr", "fr"),
        NeuralVoice("if_sara", "it", "it"),
        NeuralVoice("im_nicola", "it", "it"),
        NeuralVoice("pf_dora", "pt-BR", "pt"),
        NeuralVoice("pm_alex", "pt-BR", "pt"),
        NeuralVoice("pm_santa", "pt-BR", "pt"),
        NeuralVoice("hf_alpha", "hi", "hi"),
        NeuralVoice("hf_beta", "hi", "hi"),
        NeuralVoice("hm_omega", "hi", "hi"),
        NeuralVoice("hm_psi", "hi", "hi"),
        NeuralVoice("zf_xiaobei", "zh", "zh"),
        NeuralVoice("zf_xiaoni", "zh", "zh"),
        NeuralVoice("zf_xiaoxiao", "zh", "zh"),
        NeuralVoice("zf_xiaoyi", "zh", "zh"),
        NeuralVoice("zm_yunjian", "zh", "zh"),
        NeuralVoice("zm_yunxi", "zh", "zh"),
        NeuralVoice("zm_yunxia", "zh", "zh"),
        NeuralVoice("zm_yunyang", "zh", "zh"),
        NeuralVoice("jf_alpha", "ja", "ja"),
        NeuralVoice("jf_gongitsune", "ja", "ja"),
        NeuralVoice("jf_nezumi", "ja", "ja"),
        NeuralVoice("jf_tebukuro", "ja", "ja"),
        NeuralVoice("jm_kumo", "ja", "ja"),
    )

    fun supports(languageTag: String): Boolean =
        base(languageTag) in kokoro.languages

    fun voiceById(id: String?): NeuralVoice? =
        id?.let { wanted -> allVoices.firstOrNull { it.id == wanted } }

    fun neuralVoiceKey(id: String): String = NEURAL_PREFIX + id

    fun neuralVoiceId(selection: String?): String? =
        selection?.takeIf { it.startsWith(NEURAL_PREFIX) }?.removePrefix(NEURAL_PREFIX)

    /** Voces del modelo para el idioma destino (en inglés distingue US/GB). */
    fun voicesFor(languageTag: String): List<NeuralVoice> {
        val tag = languageTag.trim().lowercase(Locale.ROOT)
        return if (base(tag) == "en") {
            val locale = if (tag.startsWith("en-gb")) "en-GB" else "en-US"
            allVoices.filter { it.locale == locale }
        } else {
            val code = base(tag)
            allVoices.filter { it.language == code }
        }
    }

    fun defaultVoiceFor(languageTag: String): NeuralVoice? =
        voicesFor(languageTag).firstOrNull()

    fun voiceFor(languageTag: String): String? =
        defaultVoiceFor(languageTag)?.id

    fun localeFor(languageTag: String): String =
        defaultVoiceFor(languageTag)?.locale ?: base(languageTag)

    private fun base(languageTag: String): String =
        languageTag.trim().substringBefore('-').substringBefore('_').lowercase(Locale.ROOT)

    fun dir(context: Context): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        return File(base, "voice").apply { mkdirs() }
    }

    fun fileFor(context: Context): File = File(dir(context), kokoro.fileName)

    fun isInstalled(context: Context): Boolean {
        val file = fileFor(context)
        return file.isFile && file.length() >= kokoro.sizeBytes - 4096L
    }

    fun enabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_NEURAL_ENABLED, true)

    fun setEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_NEURAL_ENABLED, value).apply()
    }

    fun delete(context: Context): Boolean {
        val file = fileFor(context)
        return !file.exists() || file.delete()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    suspend fun download(
        context: Context,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val target = fileFor(context)
        if (target.isFile && target.length() >= kokoro.sizeBytes - 4096L) {
            onProgress(kokoro.sizeBytes, kokoro.sizeBytes)
            return@withContext target
        }
        val part = File(target.parentFile, "${kokoro.fileName}.part")
        downloadFrom(kokoro.url, part, onProgress)
        if (target.exists()) target.delete()
        if (!part.renameTo(target)) {
            part.copyTo(target, overwrite = true)
            part.delete()
        }
        target
    }

    private suspend fun downloadFrom(
        url: String,
        part: File,
        onProgress: (Long, Long) -> Unit,
    ) {
        var existing = if (part.exists()) part.length() else 0L
        if (existing > kokoro.sizeBytes) {
            part.delete()
            existing = 0L
        }
        if (existing == kokoro.sizeBytes) {
            onProgress(existing, existing)
            return
        }

        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 25_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("Accept-Encoding", "identity")
            setRequestProperty("User-Agent", "NeonTranslate/1.6 (Android)")
            if (existing > 0) setRequestProperty("Range", "bytes=$existing-")
        }

        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                val detail = when (code) {
                    401, 403 -> "La voz no está disponible públicamente."
                    404 -> "El servidor de la voz no la encuentra."
                    else -> "HTTP $code"
                }
                throw IllegalStateException(detail)
            }
            if (code != 206 && existing > 0) {
                existing = 0L
                part.delete()
            }
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: kokoro.sizeBytes
            conn.inputStream.use { input ->
                FileOutputStream(part, existing > 0).use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var downloaded = existing
                    onProgress(downloaded, total)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        downloaded += read
                        onProgress(downloaded, total)
                    }
                    out.flush()
                }
            }
            if (part.length() < kokoro.sizeBytes - 4096L) {
                throw IllegalStateException(
                    "Descarga incompleta. Pulsa descargar de nuevo para reanudar.",
                )
            }
        } finally {
            conn.disconnect()
        }
    }
}
