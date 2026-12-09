package com.apkscode.neontranslate.data

import com.apkscode.neontranslate.BuildConfig
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.net.URLEncoder

data class OnlineResult(
    val text: String,
    val service: String,
)

/**
 * Traducción online con proveedores que permiten uso gratuito o autoalojado.
 *
 * Prioridad:
 * 1. LibreTranslate, si se configuró `neonLibreTranslateUrl`.
 * 2. MyMemory, que no requiere clave pero tiene cuota y envía el texto a un
 *    tercero. La app lo indica en la nota del resultado.
 *
 * El endpoint no oficial de Google (`client=gtx`) se eliminó: no tiene SLA,
 * puede bloquear la IP y va contra sus condiciones de uso.
 */
object OnlineTranslator {

    private const val USER_AGENT = "NeonTranslate/1.8.0 (Android)"
    private const val MYMEMORY_ENDPOINT = "https://api.mymemory.translated.net/get"

    suspend fun translate(text: String, source: String, target: String): OnlineResult {
        val libre = try {
            libreTranslate(text, source, target)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (!libre.isNullOrBlank()) {
            return OnlineResult(libre, "LibreTranslate")
        }
        return OnlineResult(myMemory(text, source, target), "MyMemory")
    }

    private suspend fun libreTranslate(text: String, source: String, target: String): String? {
        val base = BuildConfig.LIBRE_TRANSLATE_URL.trim().trimEnd('/')
        if (base.isEmpty()) return null

        val payload = JSONObject()
            .put("q", text)
            .put("source", source)
            .put("target", target)
            .put("format", "text")
        val apiKey = BuildConfig.LIBRE_TRANSLATE_API_KEY
        if (apiKey.isNotBlank()) payload.put("api_key", apiKey)

        val body = Http.postJson("$base/translate", payload.toString(), USER_AGENT)
        val json = JSONObject(body)
        if (json.has("error")) {
            throw IllegalStateException(json.optString("error"))
        }
        return json.optString("translatedText").trim().takeIf { it.isNotBlank() }
    }

    private suspend fun myMemory(text: String, source: String, target: String): String {
        val url = "$MYMEMORY_ENDPOINT?q=${URLEncoder.encode(text, "UTF-8")}" +
            "&langpair=${URLEncoder.encode(source, "UTF-8")}%7C${URLEncoder.encode(target, "UTF-8")}" +
            "&mt=1"
        val body = Http.get(url, USER_AGENT)
        return parseMyMemory(body, text, source, target)
    }

    internal fun parseMyMemory(
        body: String,
        sourceText: String,
        source: String,
        target: String,
    ): String {
        val json = JSONObject(body)
        val status = json.optInt("responseStatus", 500)
        if (status != 200) {
            throw IllegalStateException(
                decodeHtml(json.optString("responseDetails", "Error del servicio")),
            )
        }

        val fallback = json.optJSONObject("responseData")?.optString("translatedText").orEmpty()
        val matches = json.optJSONArray("matches")
        var best = ""
        var bestScore = Double.NEGATIVE_INFINITY

        if (matches != null) {
            for (index in 0 until matches.length()) {
                val match = matches.optJSONObject(index) ?: continue
                val matchTarget = match.optString("target", "")
                if (matchTarget.isNotBlank() && !matchTarget.startsWith(target, ignoreCase = true)) continue
                val raw = match.optString("translation", "")
                if (raw.isBlank()) continue
                val clean = decodeHtml(raw)
                var score = match.optString("quality", "0").toDoubleOrNull() ?: 0.0
                if (clean.contains('"') || clean.contains("WARNING", ignoreCase = true)) score -= 60.0
                if (clean.length > sourceText.length * 4) score -= 20.0
                if (clean.equals(sourceText, ignoreCase = true) && source != target) score -= 30.0
                if (score > bestScore) {
                    bestScore = score
                    best = clean
                }
            }
        }

        val result = if (best.isNotBlank()) best else decodeHtml(fallback)
        if (result.isBlank() || result.contains("MYMEMORY WARNING", ignoreCase = true)) {
            throw IllegalStateException("El servicio no devolvió una traducción.")
        }
        return result
    }

    /** Decodifica las entidades HTML más habituales sin depender de Android. */
    internal fun decodeHtml(value: String): String {
        if (!value.contains('&')) return value.trim()
        var decoded = value
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("&#(\\d+);")) {
                runCatching { String(Character.toChars(it.groupValues[1].toInt())) }
                    .getOrDefault(it.value)
            }
            .replace(Regex("&#x([0-9a-fA-F]+);")) {
                runCatching { String(Character.toChars(it.groupValues[1].toInt(16))) }
                    .getOrDefault(it.value)
            }
            .replace("&amp;", "&")
        // Algunos textos vienen con doble escapado (&amp;quot;).
        if (decoded.contains("&quot;") || decoded.contains("&#39;")) {
            decoded = decoded
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
        }
        return decoded.trim()
    }
}
