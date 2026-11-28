package com.apkscode.neontranslate.data

import android.app.PendingIntent
import android.content.Context
import android.icu.util.ULocale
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
import com.apkscode.neontranslate.offline.OfflineDictionary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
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
}

enum class TranslationProvider(val label: String) {
    ONLINE("EN LÍNEA"),
    DEVICE("DISPOSITIVO"),
    DICTIONARY("BÁSICO"),
    LOCAL("LOCAL"),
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
                provider = TranslationProvider.LOCAL,
                sourceCode = sourceCode,
                targetCode = targetCode,
                error = "Escribe un texto para traducir.",
            )
        }
        if (sourceCode != "auto" && sourceCode == targetCode) {
            return@withContext TranslationResult(
                text = input,
                provider = TranslationProvider.LOCAL,
                sourceCode = sourceCode,
                targetCode = targetCode,
                note = "El idioma de origen y destino es el mismo.",
            )
        }

        val detections = if (sourceCode == "auto") {
            LanguageDetector.detectCandidates(input)
        } else {
            listOf(Detection(sourceCode, 1f))
        }
        val detected = detections.first()

        if (mode != TranslationMode.ONLINE) {
            val offlineResult = offline(context, input, detections, targetCode)
            if (offlineResult.error == null || mode == TranslationMode.OFFLINE) {
                return@withContext offlineResult
            }
        }

        val onlineErrors = mutableListOf<String>()
        for (candidate in detections.take(3)) {
            try {
                val translated = translateOnline(input, candidate.code, targetCode)
                if (translated.isNotBlank()) {
                    return@withContext TranslationResult(
                        text = translated,
                        provider = TranslationProvider.ONLINE,
                        sourceCode = candidate.code,
                        targetCode = targetCode,
                        detectedCode = if (sourceCode == "auto") candidate.code else null,
                        confidence = candidate.confidence,
                    )
                }
            } catch (e: Exception) {
                onlineErrors.add(e.message ?: "Error de red")
            }
        }

        if (mode == TranslationMode.ONLINE) {
            return@withContext TranslationResult(
                text = "",
                provider = TranslationProvider.ONLINE,
                sourceCode = detected.code,
                targetCode = targetCode,
                detectedCode = if (sourceCode == "auto") detected.code else null,
                confidence = detected.confidence,
                error = onlineErrors.firstOrNull() ?: "No se pudo traducir en línea.",
            )
        }

        offline(context, input, detections, targetCode).copy(
            note = "Sin conexión: se usó la traducción integrada.",
        )
    }

    fun modelSettingsIntent(context: Context): PendingIntent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        return runCatching {
            val manager = context.getSystemService(TranslationManager::class.java)
            manager?.onDeviceTranslationSettingsActivityIntent
        }.getOrNull()
    }

    private suspend fun offline(
        context: Context,
        text: String,
        detections: List<Detection>,
        targetCode: String,
    ): TranslationResult {
        val detected = detections.first()
        for (candidate in detections) {
            val onDevice = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching {
                    translateOnDevice(context, text, candidate.code, targetCode)
                }.getOrNull()
            } else {
                null
            }
            if (!onDevice.isNullOrBlank()) {
                return TranslationResult(
                    text = onDevice,
                    provider = TranslationProvider.DEVICE,
                    sourceCode = candidate.code,
                    targetCode = targetCode,
                    detectedCode = if (candidate != detected) candidate.code else null,
                    confidence = candidate.confidence,
                )
            }
        }

        for (candidate in detections) {
            val exact = OfflineDictionary.translate(text, candidate.code, targetCode)
            if (!exact.isNullOrBlank()) {
                return TranslationResult(
                    text = exact,
                    provider = TranslationProvider.DICTIONARY,
                    sourceCode = candidate.code,
                    targetCode = targetCode,
                    detectedCode = if (candidate != detected) candidate.code else null,
                    confidence = candidate.confidence,
                    note = "Traducción básica integrada.",
                )
            }
        }

        for (candidate in detections) {
            val byWords = OfflineDictionary.translateWords(text, candidate.code, targetCode)
            if (byWords.trim().lowercase() != text.trim().lowercase()) {
                return TranslationResult(
                    text = byWords,
                    provider = TranslationProvider.DICTIONARY,
                    sourceCode = candidate.code,
                    targetCode = targetCode,
                    detectedCode = if (candidate != detected) candidate.code else null,
                    confidence = candidate.confidence,
                    note = "Traducción básica palabra por palabra.",
                )
            }
        }

        return TranslationResult(
            text = "",
            provider = TranslationProvider.DICTIONARY,
            sourceCode = detected.code,
            targetCode = targetCode,
            error = "No hay modelo offline para este par de idiomas. Instala los modelos del sistema o usa EN LÍNEA.",
        )
    }

    private suspend fun translateOnline(text: String, source: String, target: String): String {
        val chunks = chunk(text)
        val translated = chunks.map { part ->
            val url = "https://api.mymemory.translated.net/get?q=${
                URLEncoder.encode(part, "UTF-8")
            }&langpair=${URLEncoder.encode(source, "UTF-8")}%7C${URLEncoder.encode(target, "UTF-8")}&mt=1"
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 12_000
            connection.readTimeout = 20_000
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
            result
        }
        return translated.joinToString(" ")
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

    private fun decode(value: String): String = Html.fromHtml(value, Html.FROM_HTML_MODE_LEGACY).toString().trim()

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
