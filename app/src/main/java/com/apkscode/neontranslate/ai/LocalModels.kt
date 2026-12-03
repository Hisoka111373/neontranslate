package com.apkscode.neontranslate.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class LocalModelInfo(
    val id: String,
    val name: String,
    val fileName: String,
    val urls: List<String>,
    val sizeBytes: Long,
    val description: String,
    val badge: String,
)

object LocalModels {

    const val PREFS = "neontranslate_ai"
    const val KEY_SELECTED = "selected_model"
    const val KEY_SELECTED_PATH = "selected_model_path"

    val catalog: List<LocalModelInfo> = listOf(
        LocalModelInfo(
            id = "gemma-270m",
            name = "Gemma 3 270M",
            fileName = "gemma3-270m-it.litertlm",
            urls = listOf(
                "https://huggingface.co/warped-community/gemma-3-270m-it-litert-lm/resolve/main/gemma-3-270m-it.litertlm",
            ),
            sizeBytes = 304_005_120L,
            description = "El más rápido y ligero. Ideal para frases cortas y viajes.",
            badge = "ULTRALIGERO",
        ),
        LocalModelInfo(
            id = "qwen-0.6b",
            name = "Qwen3 0.6B",
            fileName = "qwen3_0.6b_nothink_q4_block32_ekv1280.litertlm",
            urls = listOf(
                "https://huggingface.co/litert-community/Qwen3-0.6B-int4/resolve/main/qwen3_0.6b_nothink_q4_block32_ekv1280.litertlm",
                "https://huggingface.co/litert-community/Qwen3-0.6B-int4/resolve/main/qwen3_0.6b_q4_block32_ekv1280.litertlm",
            ),
            sizeBytes = 347_251_840L,
            description = "Equilibrio entre velocidad y calidad. Más de 100 idiomas.",
            badge = "EQUILIBRADO",
        ),
        LocalModelInfo(
            id = "gemma-1b",
            name = "Gemma 3 1B",
            fileName = "gemma3-1b-it-int4.litertlm",
            urls = listOf(
                "https://huggingface.co/lotapa/gemma3-1b-it-int4.litertlm/resolve/main/gemma3-1b-it-int4.litertlm",
                "https://huggingface.co/litert-community/Gemma3-1B-IT/resolve/main/gemma3-1b-it-int4.litertlm",
            ),
            sizeBytes = 584_417_280L,
            description = "Mejor calidad en frases largas. Necesita más espacio y RAM.",
            badge = "CALIDAD",
        ),
    )

    fun modelsDir(context: Context): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        return File(base, "models").apply { mkdirs() }
    }

    fun fileFor(context: Context, model: LocalModelInfo): File =
        File(modelsDir(context), model.fileName)

    fun isInstalled(context: Context, model: LocalModelInfo): Boolean {
        val file = fileFor(context, model)
        return file.isFile && file.length() > 1024 * 1024
    }

    fun installed(context: Context): List<File> =
        (modelsDir(context).listFiles() ?: emptyArray())
            .filter { it.isFile && it.name.endsWith(".litertlm", ignoreCase = true) }
            .sortedBy { it.name.lowercase(Locale.ROOT) }

    fun anyInstalled(context: Context): Boolean = installed(context).isNotEmpty()

    fun selected(context: Context): LocalModelInfo? {
        val id = prefs(context).getString(KEY_SELECTED, null) ?: return null
        return catalog.firstOrNull { it.id == id }
    }

    fun setSelected(context: Context, model: LocalModelInfo) {
        prefs(context).edit()
            .putString(KEY_SELECTED, model.id)
            .remove(KEY_SELECTED_PATH)
            .apply()
    }

    fun setSelectedFile(context: Context, file: File) {
        prefs(context).edit()
            .putString(KEY_SELECTED_PATH, file.absolutePath)
            .remove(KEY_SELECTED)
            .apply()
    }

    fun selectedFile(context: Context): File? {
        val path = prefs(context).getString(KEY_SELECTED_PATH, null) ?: return null
        val file = File(path)
        return file.takeIf { it.isFile && it.length() > 1024 * 1024 }
    }

    fun isSelected(context: Context, file: File): Boolean {
        val chosen = selectedFile(context)
        if (chosen != null) return chosen.absolutePath == file.absolutePath
        return selected(context)?.fileName == file.name
    }

    /**
     * Modelo que debe usar el motor local: el elegido si sigue instalado, o el
     * primer .litertlm que exista (incluidos los importados a mano).
     */
    fun activeModel(context: Context): File? {
        selectedFile(context)?.let { return it }
        val chosen = selected(context)?.let { fileFor(context, it) }
        if (chosen != null && chosen.isFile && chosen.length() > 1024 * 1024) return chosen
        return installed(context).firstOrNull()
    }

    fun nameFor(context: Context, file: File): String {
        catalog.firstOrNull { it.fileName == file.name }?.let { return it.name }
        return file.name.substringBeforeLast('.')
    }

    fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    suspend fun download(
        context: Context,
        model: LocalModelInfo,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        if (isInstalled(context, model)) return@withContext fileFor(context, model)
        val dir = modelsDir(context)
        val target = File(dir, model.fileName)
        val part = File(dir, model.fileName + ".part")

        var lastError = "Sin conexión con el servidor."
        for (url in model.urls) {
            try {
                downloadFrom(url, part, model, onProgress)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e.message ?: lastError
                continue
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            setSelected(context, model)
            return@withContext target
        }
        throw IllegalStateException(lastError)
    }

    private suspend fun downloadFrom(
        url: String,
        part: File,
        model: LocalModelInfo,
        onProgress: (Long, Long) -> Unit,
    ) {
        var existing = if (part.exists()) part.length() else 0L
        if (model.sizeBytes > 0 && existing > model.sizeBytes) {
            part.delete()
            existing = 0L
        }
        if (model.sizeBytes > 0 && existing == model.sizeBytes) {
            onProgress(existing, existing)
            return
        }

        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 25_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("Accept-Encoding", "identity")
            setRequestProperty("User-Agent", "NeonTranslate/1.1 (Android)")
            if (existing > 0) setRequestProperty("Range", "bytes=$existing-")
        }

        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                val detail = when (code) {
                    401, 403 -> "El modelo no está disponible públicamente."
                    404 -> "El servidor del modelo no lo encuentra."
                    else -> "HTTP $code"
                }
                throw IllegalStateException(detail)
            }
            if (code != 206 && existing > 0) {
                existing = 0L
                part.delete()
            }
            val total = if (model.sizeBytes > 0) model.sizeBytes else conn.contentLengthLong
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
            if (model.sizeBytes > 0 && part.length() != model.sizeBytes) {
                throw IllegalStateException(
                    "Descarga incompleta (${humanSize(part.length())} de ${humanSize(model.sizeBytes)}). " +
                        "Pulsa descargar de nuevo para reanudar.",
                )
            }
        } finally {
            conn.disconnect()
        }
    }

    suspend fun importFromUri(context: Context, uri: Uri): File = withContext(Dispatchers.IO) {
        val dir = modelsDir(context)
        val rawName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }
        val safe = (rawName ?: "modelo-importado.litertlm")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(80)
        val name = if (safe.endsWith(".litertlm", ignoreCase = true)) safe else "$safe.litertlm"
        var target = File(dir, name)
        if (target.exists()) {
            target = File(dir, "importado-${System.currentTimeMillis()}-$name")
        }
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(target).use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("No se pudo abrir el archivo.")
        if (target.length() < 1024 * 1024) {
            target.delete()
            throw IllegalStateException("El archivo no parece un modelo .litertlm válido.")
        }
        target
    }

    fun delete(context: Context, file: File): Boolean {
        if (file.canonicalPath == LiteRtTranslator.currentPath()) LiteRtTranslator.close()
        return file.delete()
    }

    fun humanSize(bytes: Long): String {
        if (bytes <= 0) return "?"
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
            String.format(Locale.US, "%.1f %s", value, units[unit])
        }
    }
}
