package com.apkscode.neontranslate.data

import android.app.PendingIntent
import android.content.Context
import android.icu.util.ULocale
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.CancellationSignal
import android.view.translation.TranslationCapability
import android.view.translation.TranslationContext
import android.view.translation.TranslationManager
import android.view.translation.TranslationRequest
import android.view.translation.TranslationRequestValue
import android.view.translation.TranslationResponse
import android.view.translation.TranslationSpec
import android.view.translation.Translator
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.apkscode.neontranslate.BuildConfig
import com.apkscode.neontranslate.LocaleHelper
import com.apkscode.neontranslate.R
import com.apkscode.neontranslate.ai.LiteRtTranslator
import com.apkscode.neontranslate.ai.LocalModels
import com.apkscode.neontranslate.offline.OfflineDictionary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.function.Consumer
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

enum class TranslationMode(val label: String) {
    AUTO("AUTO"),
    ONLINE("EN LÍNEA"),
    OFFLINE("OFFLINE"),
    LOCAL_AI("IA LOCAL"),
}

enum class TranslationProvider(val label: String) {
    ONLINE("EN LÍNEA"),
    MLKIT("ML KIT"),
    DEVICE("DISPOSITIVO"),
    LOCAL_AI("IA LOCAL"),
    DICTIONARY("BÁSICO"),
}

data class TranslationResult(
    val text: String,
    val provider: TranslationProvider,
    val sourceCode: String,
    val targetCode: String,
    val detectedCode: String? = null,
    val confidence: Float = 0f,
    val error: String? = null,
    val note: String? = null,
    val cacheable: Boolean = true,
)

object TranslationEngine {

    private const val CACHE_LIMIT = 120

    private val cache = object : LinkedHashMap<String, TranslationResult>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TranslationResult>?) =
            size > CACHE_LIMIT
    }

    private fun cacheKey(
        mode: TranslationMode,
        sourceCode: String,
        targetCode: String,
        input: String,
    ): String = "${mode.name}|$sourceCode|$targetCode|$input"

    private fun cached(key: String, context: Context): TranslationResult? = synchronized(cache) {
        val value = cache[key] ?: return@synchronized null
        value.copy(
            note = value.note ?: LocaleHelper.wrap(context).getString(R.string.note_cached),
            cacheable = false,
        )
    }

    private fun store(key: String, result: TranslationResult) {
        if (
            result.cacheable &&
            result.error == null &&
            result.text.isNotBlank()
        ) {
            synchronized(cache) { cache[key] = result }
        }
    }

    fun clearCache() {
        synchronized(cache) { cache.clear() }
    }

    suspend fun translate(
        context: Context,
        text: String,
        sourceCode: String,
        targetCode: String,
        mode: TranslationMode,
    ): TranslationResult = withContext(Dispatchers.IO) {
        val input = text.trim()
        if (input.isEmpty()) {
            return@withContext TranslationResult(
                text = "",
                provider = TranslationProvider.LOCAL_AI,
                sourceCode = sourceCode,
                targetCode = targetCode,
                error = "Escribe un texto para traducir.",
            )
        }
        if (sourceCode != "auto" && sourceCode == targetCode) {
            return@withContext TranslationResult(
                text = input,
                provider = TranslationProvider.LOCAL_AI,
                sourceCode = sourceCode,
                targetCode = targetCode,
                note = LocaleHelper.wrap(context).getString(R.string.note_same_language),
            )
        }

        val key = cacheKey(mode, sourceCode, targetCode, input)
        cached(key, context)?.let { return@withContext it }

        val online = isOnline(context)
        val detections = detect(context, input, sourceCode)
        val detected = detections.first()
        if (detected.code == targetCode) {
            return@withContext TranslationResult(
                text = input,
                provider = TranslationProvider.LOCAL_AI,
                sourceCode = detected.code,
                targetCode = targetCode,
                detectedCode = if (sourceCode == "auto") detected.code else null,
                confidence = detected.confidence,
                note = LocaleHelper.wrap(context).getString(R.string.note_already_target),
            )
        }

        val result = when (mode) {
            TranslationMode.LOCAL_AI -> try {
                localAi(context, input, sourceCode, detected, targetCode)
            } catch (e: Exception) {
                TranslationResult(
                    text = "",
                    provider = TranslationProvider.LOCAL_AI,
                    sourceCode = detected.code,
                    targetCode = targetCode,
                    detectedCode = if (sourceCode == "auto") detected.code else null,
                    error = e.message ?: "La IA local falló.",
                )
            }

            TranslationMode.ONLINE ->
                online(context, input, detections, sourceCode, targetCode)

            TranslationMode.OFFLINE -> offline(
                context = context,
                input = input,
                detections = detections,
                sourceCode = sourceCode,
                targetCode = targetCode,
                allowDownload = online,
            )

            TranslationMode.AUTO -> {
                // Sin servidor LibreTranslate propio, ML Kit (red neuronal en el
                // dispositivo) traduce mejor y más estable que MyMemory: va primero.
                val mlFirst = if (BuildConfig.LIBRE_TRANSLATE_URL.isBlank()) {
                    mlKit(context, input, detections, sourceCode, targetCode, allowDownload = online)
                } else {
                    null
                }
                val onlineResult = if (mlFirst != null) {
                    null
                } else if (online) {
                    online(context, input, detections, sourceCode, targetCode)
                } else {
                    null
                }
                if (mlFirst != null) {
                    mlFirst
                } else if (
                    onlineResult != null &&
                    onlineResult.error == null &&
                    onlineResult.text.isNotBlank()
                ) {
                    onlineResult
                } else {
                    val fallback = offline(
                        context = context,
                        input = input,
                        detections = detections,
                        sourceCode = sourceCode,
                        targetCode = targetCode,
                        allowDownload = online,
                    )
                    if (fallback.error == null) {
                        fallback
                    } else if (!online) {
                        fallback.copy(
                            note = LocaleHelper.wrap(context)
                                .getString(R.string.note_offline_fallback),
                            cacheable = false,
                        )
                    } else {
                        onlineResult ?: fallback
                    }
                }
            }
        }
        store(key, result)
        result
    }

    fun modelSettingsIntent(context: Context): PendingIntent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        return runCatching {
            val manager = context.getSystemService(TranslationManager::class.java)
            manager?.onDeviceTranslationSettingsActivityIntent
        }.getOrNull()
    }

    fun isOnline(context: Context): Boolean = runCatching {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)

    private suspend fun detect(
        context: Context,
        text: String,
        sourceCode: String,
    ): List<Detection> {
        if (sourceCode != "auto") return listOf(Detection(sourceCode, 1f))
        val heuristic = LanguageDetector.detectCandidates(text)
        if (heuristic.first().confidence >= 0.9f) return heuristic
        val identified = MlKitTranslator.identify(text)?.substringBefore('-')
        if (!identified.isNullOrBlank()) {
            val rest = heuristic.filterNot { it.code == identified }
            return listOf(Detection(identified, 0.92f)) + rest
        }
        return heuristic
    }

    private suspend fun online(
        context: Context,
        input: String,
        detections: List<Detection>,
        sourceCode: String,
        targetCode: String,
    ): TranslationResult {
        val detected = detections.first()
        val errors = mutableListOf<String>()
        for (candidate in detections.take(3)) {
            try {
                val translated = translateOnline(input, candidate.code, targetCode)
                // Si "traduce" devolviendo el mismo texto, el idioma de origen
                // casi seguro es otro: probamos el siguiente candidato.
                val unchanged = candidate.code != targetCode &&
                    translated.text.trim().equals(input.trim(), ignoreCase = true) &&
                    input.any { it.isLetter() }
                if (unchanged) {
                    errors.add("El servicio devolvió el mismo texto (idioma de origen ${candidate.code}).")
                    continue
                }
                if (translated.text.isNotBlank()) {
                    return TranslationResult(
                        text = translated.text,
                        provider = TranslationProvider.ONLINE,
                        sourceCode = candidate.code,
                        targetCode = targetCode,
                        detectedCode = if (sourceCode == "auto") candidate.code else null,
                        confidence = candidate.confidence,
                        note = LocaleHelper.wrap(context)
                            .getString(R.string.note_online_service, translated.service),
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                errors.add(e.message ?: "Error de red")
            }
        }
        return TranslationResult(
            text = "",
            provider = TranslationProvider.ONLINE,
            sourceCode = detected.code,
            targetCode = targetCode,
            detectedCode = if (sourceCode == "auto") detected.code else null,
            confidence = detected.confidence,
            error = errors.firstOrNull() ?: "No se pudo traducir en línea.",
        )
    }

    private suspend fun mlKit(
        context: Context,
        input: String,
        detections: List<Detection>,
        sourceCode: String,
        targetCode: String,
        allowDownload: Boolean,
    ): TranslationResult? {
        for (candidate in detections) {
            if (candidate.code == targetCode) continue
            if (!MlKitTranslator.supports(candidate.code) || !MlKitTranslator.supports(targetCode)) continue
            val translated = MlKitTranslator.translate(
                text = input,
                source = candidate.code,
                target = targetCode,
                allowDownload = allowDownload,
            )
            if (!translated.isNullOrBlank() && !translated.equals(input, ignoreCase = true)) {
                return TranslationResult(
                    text = translated,
                    provider = TranslationProvider.MLKIT,
                    sourceCode = candidate.code,
                    targetCode = targetCode,
                    detectedCode = if (sourceCode == "auto") candidate.code else null,
                    confidence = candidate.confidence,
                    note = LocaleHelper.wrap(context).getString(R.string.note_mlkit),
                )
            }
        }
        return null
    }

    private suspend fun offline(
        context: Context,
        input: String,
        detections: List<Detection>,
        sourceCode: String,
        targetCode: String,
        allowDownload: Boolean,
    ): TranslationResult {
        val detected = detections.first()

        mlKit(context, input, detections, sourceCode, targetCode, allowDownload)?.let { return it }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            for (candidate in detections) {
                val onDevice = runCatching {
                    translateOnDevice(context, input, candidate.code, targetCode)
                }.getOrNull()
                if (!onDevice.isNullOrBlank()) {
                    return TranslationResult(
                        text = onDevice,
                        provider = TranslationProvider.DEVICE,
                        sourceCode = candidate.code,
                        targetCode = targetCode,
                        detectedCode = if (sourceCode == "auto") candidate.code else null,
                        confidence = candidate.confidence,
                    )
                }
            }
        }

        val localError = runCatching {
            localAi(context, input, sourceCode, detected, targetCode)
        }.getOrElse { e ->
            TranslationResult(
                text = "",
                provider = TranslationProvider.LOCAL_AI,
                sourceCode = detected.code,
                targetCode = targetCode,
                error = e.message ?: "La IA local falló.",
            )
        }
        if (localError.error == null && localError.text.isNotBlank()) return localError

        for (candidate in detections) {
            val exact = OfflineDictionary.translate(input, candidate.code, targetCode)
            if (!exact.isNullOrBlank()) {
                return TranslationResult(
                    text = exact,
                    provider = TranslationProvider.DICTIONARY,
                    sourceCode = candidate.code,
                    targetCode = targetCode,
                    detectedCode = if (sourceCode == "auto") candidate.code else null,
                    confidence = candidate.confidence,
                    note = LocaleHelper.wrap(context).getString(R.string.note_dictionary_phrase),
                )
            }
        }

        for (candidate in detections) {
            val byWords = OfflineDictionary.translateWords(input, candidate.code, targetCode)
            if (byWords.trim().lowercase() != input.trim().lowercase()) {
                return TranslationResult(
                    text = byWords,
                    provider = TranslationProvider.DICTIONARY,
                    sourceCode = candidate.code,
                    targetCode = targetCode,
                    detectedCode = if (sourceCode == "auto") candidate.code else null,
                    confidence = candidate.confidence,
                    note = LocaleHelper.wrap(context).getString(R.string.note_dictionary_words),
                )
            }
        }

        return TranslationResult(
            text = "",
            provider = TranslationProvider.LOCAL_AI,
            sourceCode = detected.code,
            targetCode = targetCode,
            detectedCode = if (sourceCode == "auto") detected.code else null,
            error = localError.error
                ?: "No hay motor offline para este idioma. Descarga un modelo de IA local o usa EN LÍNEA.",
        )
    }

    private suspend fun localAi(
        context: Context,
        input: String,
        sourceCode: String,
        detected: Detection,
        targetCode: String,
    ): TranslationResult {
        val model: File = LocalModels.activeModel(context)
            ?: return TranslationResult(
                text = "",
                provider = TranslationProvider.LOCAL_AI,
                sourceCode = detected.code,
                targetCode = targetCode,
                error = "No hay modelo de IA local. Abre MODELO IA y descarga uno.",
            )
        val translated = LiteRtTranslator.translate(
            context = context,
            file = model,
            text = input,
            sourceCode = if (sourceCode == "auto") "auto" else sourceCode,
            targetCode = targetCode,
        )
        if (translated.isBlank()) {
            return TranslationResult(
                text = "",
                provider = TranslationProvider.LOCAL_AI,
                sourceCode = detected.code,
                targetCode = targetCode,
                error = "La IA local no devolvió texto.",
            )
        }
        return TranslationResult(
            text = translated,
            provider = TranslationProvider.LOCAL_AI,
            sourceCode = if (sourceCode == "auto") detected.code else sourceCode,
            targetCode = targetCode,
            detectedCode = if (sourceCode == "auto") detected.code else null,
            confidence = detected.confidence,
            note = LocaleHelper.wrap(context).getString(
                R.string.note_local_model,
                LocalModels.nameFor(context, model),
            ),
        )
    }

    private suspend fun translateOnline(
        text: String,
        source: String,
        target: String,
    ): OnlineResult = coroutineScope {
        val chunks = TextChunker.chunk(text)
        val semaphore = Semaphore(2)
        val results = chunks.map { chunk ->
            async(Dispatchers.IO) {
                semaphore.withPermit { OnlineTranslator.translate(chunk.text, source, target) }
            }
        }.awaitAll()
        val services = results.map { it.service }.distinct().joinToString(" + ")
        OnlineResult(
            text = TextChunker.join(chunks, results.map { it.text }),
            service = services.ifBlank { "online" },
        )
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private suspend fun translateOnDevice(
        context: Context,
        text: String,
        source: String,
        target: String,
    ): String? = withContext(Dispatchers.IO) {
        val manager = context.getSystemService(TranslationManager::class.java)
            ?: return@withContext null
        val capabilities = manager.getOnDeviceTranslationCapabilities(
            TranslationSpec.DATA_FORMAT_TEXT,
            TranslationSpec.DATA_FORMAT_TEXT,
        )
        val ready = capabilities.any { capability ->
            capability.state == TranslationCapability.STATE_ON_DEVICE &&
                capability.sourceSpec.locale.language.equals(source, ignoreCase = true) &&
                capability.targetSpec.locale.language.equals(target, ignoreCase = true)
        }
        if (!ready) return@withContext null

        val sourceSpec = TranslationSpec(ULocale.forLanguageTag(source), TranslationSpec.DATA_FORMAT_TEXT)
        val targetSpec = TranslationSpec(ULocale.forLanguageTag(target), TranslationSpec.DATA_FORMAT_TEXT)
        val translationContext = TranslationContext.Builder(sourceSpec, targetSpec)
            .setTranslationFlags(TranslationContext.FLAG_LOW_LATENCY)
            .build()

        suspendCoroutine { continuation ->
            var resumed = false
            manager.createOnDeviceTranslator(
                translationContext,
                ContextCompat.getMainExecutor(context),
                Consumer { translator: Translator? ->
                    if (translator == null) {
                        if (!resumed) {
                            resumed = true
                            continuation.resume(null)
                        }
                        return@Consumer
                    }
                    val request = TranslationRequest.Builder()
                        .setTranslationRequestValues(
                            mutableListOf(TranslationRequestValue.forText(text)),
                        )
                        .build()
                    translator.translate(
                        request,
                        CancellationSignal(),
                        ContextCompat.getMainExecutor(context),
                        Consumer { response ->
                            if (resumed) return@Consumer
                            resumed = true
                            val value = response?.translationResponseValues?.get(0)
                            val output = value?.text?.toString()?.trim()
                                ?.takeIf {
                                    it.isNotBlank() &&
                                        response.translationStatus == TranslationResponse.TRANSLATION_STATUS_SUCCESS
                                }
                            runCatching { translator.destroy() }
                            continuation.resume(output)
                        },
                    )
                },
            )
        }
    }
}
