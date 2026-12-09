package com.apkscode.neontranslate.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Cliente HTTP mínimo con reintentos y backoff.
 *
 * No usa dependencias externas para mantener el APK pequeño. Todas las
 * peticiones son HTTPS.
 */
internal object Http {

    private const val CONNECT_TIMEOUT = 15_000
    private const val READ_TIMEOUT = 30_000

    suspend fun get(
        url: String,
        userAgent: String,
        headers: Map<String, String> = emptyMap(),
        attempts: Int = 3,
    ): String = request("GET", url, null, userAgent, headers, attempts)

    suspend fun postJson(
        url: String,
        body: String,
        userAgent: String,
        headers: Map<String, String> = emptyMap(),
        attempts: Int = 3,
    ): String = request(
        method = "POST",
        url = url,
        body = body,
        userAgent = userAgent,
        headers = headers + ("Content-Type" to "application/json; charset=utf-8"),
        attempts = attempts,
    )

    private suspend fun request(
        method: String,
        url: String,
        body: String?,
        userAgent: String,
        headers: Map<String, String>,
        attempts: Int,
    ): String = withContext(Dispatchers.IO) {
        var lastError: Exception? = null
        val safeAttempts = attempts.coerceAtLeast(1)

        for (attempt in 0 until safeAttempts) {
            if (attempt > 0) delay(400L shl (attempt - 1))

            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = CONNECT_TIMEOUT
                readTimeout = READ_TIMEOUT
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", userAgent)
                headers.forEach { (name, value) -> setRequestProperty(name, value) }
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
            }

            try {
                if (body != null) {
                    connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code in 200..299) return@withContext response

                val error = HttpStatusException(code, response)
                if (!error.retryable) throw error
                lastError = error
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpStatusException) {
                if (!e.retryable) throw e
                lastError = e
            } catch (e: Exception) {
                lastError = e
            } finally {
                connection.disconnect()
            }
        }

        throw lastError ?: IllegalStateException("No se pudo conectar con el servicio.")
    }

    private class HttpStatusException(
        val status: Int,
        body: String,
    ) : IllegalStateException("HTTP $status: ${body.take(240)}") {
        val retryable: Boolean get() = status == 429 || status in 500..599
    }
}
