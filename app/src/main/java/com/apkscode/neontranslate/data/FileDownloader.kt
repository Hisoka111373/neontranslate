package com.apkscode.neontranslate.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class DownloadSpec(
    val urls: List<String>,
    val fileName: String,
    val expectedSize: Long,
    val sha256: String,
    val userAgent: String,
    val displayName: String,
)

/**
 * Descarga reanudable con verificación SHA-256.
 *
 * - Reanuda usando la cabecera Range si existe un `.part`.
 * - Comprueba el tamaño final.
 * - Verifica el SHA-256 antes de renombrar el archivo definitivo.
 * - Comprueba que haya espacio libre suficiente.
 */
object FileDownloader {

    private const val FREE_SPACE_MARGIN = 64L * 1024 * 1024

    suspend fun download(
        directory: File,
        spec: DownloadSpec,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        directory.mkdirs()
        val target = File(directory, spec.fileName)
        val part = File(directory, spec.fileName + ".part")

        if (spec.expectedSize > 0 && target.isFile && target.length() == spec.expectedSize) {
            val intact = spec.sha256.isBlank() ||
                Crypto.sha256(target).equals(spec.sha256, ignoreCase = true)
            if (intact) {
                onProgress(spec.expectedSize, spec.expectedSize)
                return@withContext target
            }
            target.delete()
        }

        if (spec.expectedSize > 0) {
            val usable = directory.usableSpace
            if (usable in 1 until spec.expectedSize + FREE_SPACE_MARGIN) {
                throw IllegalStateException(
                    "Espacio insuficiente para ${spec.displayName}. " +
                        "Necesitas al menos ${formatSize(spec.expectedSize + FREE_SPACE_MARGIN)} libres.",
                )
            }
        }

        var lastError: Exception = IllegalStateException("Sin conexión con el servidor.")
        for (url in spec.urls) {
            try {
                var verified = spec.sha256.isBlank()
                for (attempt in 0..1) {
                    downloadFrom(url, part, spec, onProgress)
                    if (spec.sha256.isBlank()) {
                        verified = true
                        break
                    }
                    if (Crypto.sha256(part).equals(spec.sha256, ignoreCase = true)) {
                        verified = true
                        break
                    }
                    part.delete()
                    if (attempt == 1) {
                        throw IllegalStateException(
                            "El archivo descargado está dañado (SHA-256 no coincide). Inténtalo de nuevo.",
                        )
                    }
                }
                if (!verified) {
                    throw IllegalStateException("No se pudo verificar la integridad del archivo.")
                }

                if (target.exists()) target.delete()
                if (!part.renameTo(target)) {
                    part.copyTo(target, overwrite = true)
                    part.delete()
                }
                onProgress(spec.expectedSize, spec.expectedSize)
                return@withContext target
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw IllegalStateException(lastError.message ?: "No se pudo descargar el archivo.", lastError)
    }

    private suspend fun downloadFrom(
        url: String,
        part: File,
        spec: DownloadSpec,
        onProgress: (Long, Long) -> Unit,
    ) {
        var existing = if (part.exists()) part.length() else 0L
        if (spec.expectedSize > 0 && existing > spec.expectedSize) {
            part.delete()
            existing = 0L
        }
        if (spec.expectedSize > 0 && existing == spec.expectedSize) {
            onProgress(existing, existing)
            return
        }

        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 25_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("Accept-Encoding", "identity")
            setRequestProperty("User-Agent", spec.userAgent)
            if (existing > 0) setRequestProperty("Range", "bytes=$existing-")
        }

        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                val detail = when (code) {
                    401, 403 -> "El archivo no está disponible públicamente."
                    404 -> "El servidor no encuentra el archivo."
                    429 -> "Demasiadas peticiones al servidor. Espera un momento."
                    else -> "HTTP $code"
                }
                throw IllegalStateException(detail)
            }
            if (code != 206 && existing > 0) {
                existing = 0L
                part.delete()
            }
            val total = if (spec.expectedSize > 0) spec.expectedSize else connection.contentLengthLong
            connection.inputStream.use { input ->
                FileOutputStream(part, existing > 0).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var downloaded = existing
                    onProgress(downloaded, total)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress(downloaded, total)
                    }
                    output.flush()
                }
            }
            if (spec.expectedSize > 0 && part.length() != spec.expectedSize) {
                throw IllegalStateException(
                    "Descarga incompleta (${formatSize(part.length())} de " +
                        "${formatSize(spec.expectedSize)}). Pulsa descargar de nuevo para reanudar.",
                )
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun formatSize(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB")
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024 && unit < units.lastIndex) {
            value /= 1024
            unit++
        }
        return if (unit == 0) {
            "${value.toLong()} ${units[unit]}"
        } else {
            String.format(java.util.Locale.US, "%.1f %s", value, units[unit])
        }
    }
}
