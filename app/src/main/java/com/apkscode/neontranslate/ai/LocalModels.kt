package com.apkscode.neontranslate.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.apkscode.neontranslate.data.DownloadSpec
import com.apkscode.neontranslate.data.FileDownloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class LocalModelInfo(
    val id: String,
    val name: String,
    val fileName: String,
    val urls: List<String>,
    val sizeBytes: Long,
    val sha256: String,
    val description: String,
    val badge: String,
)

object LocalModels {

    const val PREFS = "neontranslate_ai"
    const val KEY_SELECTED = "selected_model"
    const val KEY_SELECTED_PATH = "selected_model_path"
    private const val USER_AGENT = "NeonTranslate/1.8.0 (Android)"

    /**
     * URLs fijadas a un commit de Hugging Face (no a `main`) y SHA-256 del
     * archivo LFS. Así una actualización remota no puede introducir un modelo
     * distinto sin que la app lo detecte.
     */
    val catalog: List<LocalModelInfo> = listOf(
        LocalModelInfo(
            id = "gemma-270m",
            name = "Gemma 3 270M",
            fileName = "gemma3-270m-it.litertlm",
            urls = listOf(
                "https://huggingface.co/warped-community/gemma-3-270m-it-litert-lm/resolve/" +
                    "097476ffea7815326d665251ef8716a264673b1d/gemma-3-270m-it.litertlm",
            ),
            sizeBytes = 304_005_120L,
            sha256 = "757e9119fa5bd667a2774fb470ac4afcd3190a21c677f8e69a5d6bc908abdd63",
            description = "El más rápido y ligero. Ideal para frases cortas y viajes.",
            badge = "ULTRALIGERO",
        ),
        LocalModelInfo(
            id = "qwen-0.6b",
            name = "Qwen3 0.6B",
            fileName = "qwen3_0.6b_nothink_q4_block32_ekv1280.litertlm",
            urls = listOf(
                "https://huggingface.co/litert-community/Qwen3-0.6B-int4/resolve/" +
                    "01d8620f3233a158edc2aa2c84f5d5e3fa0c02c0/" +
                    "qwen3_0.6b_nothink_q4_block32_ekv1280.litertlm",
            ),
            sizeBytes = 347_251_840L,
            sha256 = "2df6821ec12702dafd33915e7a1a1adc7c4b053f3672fd9555dfaf3a114c4139",
            description = "Equilibrio entre velocidad y calidad. Más de 100 idiomas.",
            badge = "EQUILIBRADO",
        ),
        LocalModelInfo(
            id = "gemma-1b",
            name = "Gemma 3 1B",
            fileName = "gemma3-1b-it-int4.litertlm",
            urls = listOf(
                "https://huggingface.co/lotapa/gemma3-1b-it-int4.litertlm/resolve/" +
                    "f3fe59d444eaee1d86b6c43677d0b261295bdaea/gemma3-1b-it-int4.litertlm",
            ),
            sizeBytes = 584_417_280L,
            sha256 = "1325ae366d31950f137c9c357b9fa89448b176d76998180c08ceaca78bba98be",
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
        return file.isFile && file.length() == model.sizeBytes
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
        selected(context)?.let { model ->
            if (isInstalled(context, model)) return fileFor(context, model)
        }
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
        val target = FileDownloader.download(
            directory = modelsDir(context),
            spec = DownloadSpec(
                urls = model.urls,
                fileName = model.fileName,
                expectedSize = model.sizeBytes,
                sha256 = model.sha256,
                userAgent = USER_AGENT,
                displayName = model.name,
            ),
            onProgress = onProgress,
        )
        setSelected(context, model)
        target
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
