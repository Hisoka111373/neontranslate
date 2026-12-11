package com.apkscode.neontranslate.voice

import android.content.Context
import com.apkscode.neontranslate.data.DownloadSpec
import com.apkscode.neontranslate.data.FileDownloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class VoiceModelInfo(
    val id: String,
    val name: String,
    val fileName: String,
    val url: String,
    val sizeBytes: Long,
    val sha256: String,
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
    const val KEY_KAWAII = "kawaii_voice"
    /** Tono suave que se aplica sobre la voz kawaii (más alto sonaba a robot/ardilla). */
    const val KAWAII_PITCH = 1.12f
    const val KAWAII_RATE = 1.04f
    private const val USER_AGENT = "NeonTranslate/1.8.1 (Android)"

    val kokoro = VoiceModelInfo(
        id = "kokoro-82m",
        name = "Kokoro 82M",
        fileName = "kokoro_int8_fp16.litertlm",
        url = "https://huggingface.co/litert-community/Kokoro-82M/resolve/" +
            "bdb0c6b9f81ad6622711236de0d1f1188b296fca/kokoro_int8_fp16.litertlm",
        sizeBytes = 294_783_298L,
        sha256 = "e7b931ee5d4b7104012a838c9eee240d19ea69cb3ca269041a3274f83dbb7fa1",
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

    /**
     * Voz "kawaii" elegida a mano para cada idioma: las voces femeninas más
     * jóvenes y brillantes del modelo. Si el idioma no tiene, usa la primera.
     */
    private val kawaiiIds = mapOf(
        "en-US" to "af_sky", "en-GB" to "bf_lily", "es" to "ef_dora", "fr" to "ff_siwis",
        "it" to "if_sara", "pt" to "pf_dora", "hi" to "hf_alpha", "zh" to "zf_xiaoni",
        "ja" to "jf_tebukuro",
    )

    fun kawaiiVoiceFor(languageTag: String): NeuralVoice? {
        val tag = languageTag.trim().lowercase(Locale.ROOT)
        val key = if (base(tag) == "en") (if (tag.startsWith("en-gb")) "en-GB" else "en-US") else base(tag)
        return voiceById(kawaiiIds[key]) ?: defaultVoiceFor(languageTag)
    }

    fun kawaiiEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_KAWAII, false)

    fun setKawaii(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_KAWAII, value).apply()
    }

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
        return file.isFile && file.length() == kokoro.sizeBytes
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
        if (isInstalled(context)) {
            onProgress(kokoro.sizeBytes, kokoro.sizeBytes)
            return@withContext target
        }
        FileDownloader.download(
            directory = dir(context),
            spec = DownloadSpec(
                urls = listOf(kokoro.url),
                fileName = kokoro.fileName,
                expectedSize = kokoro.sizeBytes,
                sha256 = kokoro.sha256,
                userAgent = USER_AGENT,
                displayName = kokoro.name,
            ),
            onProgress = onProgress,
        )
    }
}
