package com.apkscode.neontranslate.data

import android.app.PendingIntent
import android.content.Context
import android.icu.util.ULocale
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.CancellationSignal
import android.text.Html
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
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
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

    private fun cached(key: String): TranslationResult? = synchronized(cache) {
        val value = cache[key] ?: return@synchronized null
        value.copy(note = value.note ?: "Resultado instantáneo desde caché.")
    }

    private fun store(key: String, result: TranslationResult) {
        if (
            result.error == null &&
            result.text.isNotBlank() &&
            result.note?.contains("Sin conexión", ignoreCase = true) != true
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
                note = "El idioma de origen y destino es el mismo.",
            )
        }

        val key = cacheKey(mode, sourceCode, targetCode, input)
        cached(key)?.let { return@withContext it }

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
                note = "El texto ya está en el idioma de destino.",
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
                val onlineResult = if (online) {
                    online(context, input, detections, sourceCode, targetCode)
                } else {
                    null
                }
                if (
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
                        fallback.copy(note = "Sin conexión: se usaron los motores locales.")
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
                if (translated.isNotBlank()) {
                    return TranslationResult(
                        text = translated,
                        provider = TranslationProvider.ONLINE,
                        sourceCode = candidate.code,
                        targetCode = targetCode,
                        detectedCode = if (sourceCode == "auto") candidate.code else null,
                        confidence = candidate.confidence,
                    )
                }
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

    private suspend fun offline(
        context: Context,
        input: String,
        detections: List<Detection>,
        sourceCode: String,
        targetCode: String,
        allowDownload: Boolean,
    ): TranslationResult {
        val detected = detections.first()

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
                    note = "Modelo de Google en el dispositivo.",
                )
            }
        }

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
                    note = "Traducción básica integrada.",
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
                    note = "Traducción básica palabra por palabra.",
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
            note = "Traducido en el dispositivo · ${LocalModels.nameFor(context, model)}",
        )
    }

    private suspend fun translateOnline(text: String, source: String, target: String): String =
        coroutineScope {
            val semaphore = Semaphore(2)
            val translated = chunk(text).map { part ->
                async(Dispatchers.IO) {
                    semaphore.withPermit { translateOnlineChunk(part, source, target) }
                }
            }
            translated.awaitAll().joinToString(" ")
        }

    private fun translateOnlineChunk(part: String, source: String, target: String): String {
        val google = runCatching { translateGoogleChunk(part, source, target) }.getOrNull()
        if (!google.isNullOrBlank()) return google
        return translateMyMemoryChunk(part, source, target)
    }

    private fun translateGoogleChunk(part: String, source: String, target: String): String {
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx" +
            "&sl=${URLEncoder.encode(source, "UTF-8")}" +
            "&tl=${URLEncoder.encode(target, "UTF-8")}" +
            "&dt=t&q=${URLEncoder.encode(part, "UTF-8")}"
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 12_000
        connection.readTimeout = 20_000
        connection.setRequestProperty("User-Agent", "NeonTranslate/1.6 (Android)")
        val body = try {
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
        val root = org.json.JSONArray(body)
        val sentences = root.optJSONArray(0)
            ?: throw IllegalStateException("El servicio no devolvió una traducción.")
        val text = StringBuilder()
        for (i in 0 until sentences.length()) {
            val row = sentences.optJSONArray(i) ?: continue
            val value = row.optString(0, "")
            if (value.isNotBlank()) text.append(value)
        }
        val result = text.toString().trim()
        if (result.isBlank()) {
            throw IllegalStateException("El servicio no devolvió una traducción.")
        }
        return result
    }

    private fun translateMyMemoryChunk(part: String, source: String, target: String): String {
        val url = "https://api.mymemory.translated.net/get?q=${
            URLEncoder.encode(part, "UTF-8")
        }&langpair=${URLEncoder.encode(source, "UTF-8")}%7C${URLEncoder.encode(target, "UTF-8")}&mt=1"
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 12_000
        connection.readTimeout = 20_000
        connection.setRequestProperty("User-Agent", "NeonTranslate/1.2 (Android)")
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        connection.disconnect()
        val json = JSONObject(body)
        val status = json.optInt("responseStatus", 500)
        if (status != 200) {
            throw IllegalStateException(json.optString("responseDetails", "Error del servicio"))
        }
        val fallback = json.optJSONObject("responseData")?.optString("translatedText").orEmpty()
        val matches = json.optJSONArray("matches")
        var best = ""
        var bestScore = Double.NEGATIVE_INFINITY
        if (matches != null) {
            for (i in 0 until matches.length()) {
                val match = matches.optJSONObject(i) ?: continue
                val matchTarget = match.optString("target", "")
                if (matchTarget.isNotBlank() && !matchTarget.startsWith(target, ignoreCase = true)) continue
                val raw = match.optString("translation", "")
                if (raw.isBlank()) continue
                val clean = decode(raw)
                var score = match.optString("quality", "0").toDoubleOrNull() ?: 0.0
                if (clean.contains('"') || clean.contains("WARNING", ignoreCase = true)) score -= 60.0
                if (clean.length > part.length * 4) score -= 20.0
                if (clean.equals(part, ignoreCase = true) && source != target) score -= 30.0
                if (score > bestScore) {
                    bestScore = score
                    best = clean
                }
            }
        }
        val result = if (best.isNotBlank()) best else decode(fallback)
        if (result.isBlank() || result.contains("MYMEMORY WARNING", ignoreCase = true)) {
            throw IllegalStateException("El servicio no devolvió una traducción.")
        }
        return result
    }

    private fun chunk(text: String): List<String> {
        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        val result = mutableListOf<String>()
        var current = ""
        words.forEach { word ->
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (candidate.toByteArray(Charsets.UTF_8).size <= 450) {
                current = candidate
            } else {
                if (current.isNotBlank()) result.add(current)
                current = word
            }
        }
        if (current.isNotBlank()) result.add(current)
        return result.ifEmpty { listOf(text) }
    }

    private fun decode(value: String): String =
        Html.fromHtml(value, Html.FROM_HTML_MODE_LEGACY).toString().trim()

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
