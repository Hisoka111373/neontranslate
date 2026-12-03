package com.apkscode.neontranslate.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.apkscode.neontranslate.ai.LocalModelInfo
import com.apkscode.neontranslate.ai.LocalModels
import com.apkscode.neontranslate.data.LanguageDetector
import com.apkscode.neontranslate.data.Languages
import com.apkscode.neontranslate.data.TranslationEngine
import com.apkscode.neontranslate.data.TranslationMode
import com.apkscode.neontranslate.data.TranslationProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class HistoryItem(
    val id: Long,
    val source: String,
    val target: String,
    val input: String,
    val output: String,
    val provider: TranslationProvider,
)

data class ModelUi(
    val id: String,
    val name: String,
    val description: String,
    val badge: String,
    val size: String,
    val installed: Boolean,
    val selected: Boolean,
    val catalog: Boolean,
    val path: String? = null,
)

data class ModelDownload(
    val modelId: String,
    val name: String,
    val downloaded: Long,
    val total: Long,
    val error: String? = null,
) {
    val fraction: Float
        get() = if (total > 0) (downloaded.toFloat() / total).coerceIn(0f, 1f) else 0f
}

data class TranslateUiState(
    val input: String = "",
    val output: String = "",
    val source: String = "auto",
    val target: String = "es",
    val mode: TranslationMode = TranslationMode.AUTO,
    val busy: Boolean = false,
    val status: String = "",
    val detected: String = "",
    val provider: TranslationProvider? = null,
    val confidence: Float = 0f,
    val note: String? = null,
    val error: String? = null,
    val history: List<HistoryItem> = emptyList(),
    val detectedPreview: String = "",
    val hasLocalModel: Boolean = false,
    val activeModelName: String = "",
    val models: List<ModelUi> = emptyList(),
    val download: ModelDownload? = null,
    val importing: Boolean = false,
)

class TranslateViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(TranslateUiState())
    val uiState: StateFlow<TranslateUiState> = _uiState.asStateFlow()

    private var nextId = 0L
    private var downloadJob: Job? = null
    private val prefs = application.getSharedPreferences("neontranslate", Context.MODE_PRIVATE)

    init {
        val source = prefs.getString("source", "auto") ?: "auto"
        val target = prefs.getString("target", "es") ?: "es"
        val mode = runCatching {
            TranslationMode.valueOf(prefs.getString("mode", TranslationMode.AUTO.name)!!)
        }.getOrDefault(TranslationMode.AUTO)
        _uiState.update {
            it.copy(
                source = if (Languages.isSupported(source)) source else "auto",
                target = if (Languages.isSupported(target) && target != "auto") target else "es",
                mode = mode,
            )
        }
        refreshModels()
    }

    fun refreshModels() {
        val context = getApplication<Application>()
        val active = LocalModels.activeModel(context)
        val installed = LocalModels.installed(context)
        val catalogFiles = LocalModels.catalog.map { LocalModels.fileFor(context, it).absolutePath }.toSet()
        val models = buildList {
            LocalModels.catalog.forEach { info ->
                val file = LocalModels.fileFor(context, info)
                add(
                    ModelUi(
                        id = info.id,
                        name = info.name,
                        description = info.description,
                        badge = info.badge,
                        size = LocalModels.humanSize(info.sizeBytes),
                        installed = LocalModels.isInstalled(context, info),
                        selected = active?.absolutePath == file.absolutePath,
                        catalog = true,
                        path = file.absolutePath,
                    ),
                )
            }
            installed.filterNot { it.absolutePath in catalogFiles }.forEach { file ->
                add(
                    ModelUi(
                        id = "file:" + file.absolutePath,
                        name = LocalModels.nameFor(context, file),
                        description = "Modelo importado desde el almacenamiento.",
                        badge = "IMPORTADO",
                        size = LocalModels.humanSize(file.length()),
                        installed = true,
                        selected = active?.absolutePath == file.absolutePath,
                        catalog = false,
                        path = file.absolutePath,
                    ),
                )
            }
        }
        _uiState.update { state ->
            state.copy(
                models = models,
                hasLocalModel = active != null,
                activeModelName = active?.let { LocalModels.nameFor(context, it) } ?: "",
            )
        }
    }

    fun onInput(value: String) {
        _uiState.update { state ->
            state.copy(
                input = value,
                detectedPreview = preview(value),
                error = null,
                status = "",
            )
        }
    }

    fun onSource(code: String) {
        prefs.edit().putString("source", code).apply()
        _uiState.update { it.copy(source = code) }
    }

    fun onTarget(code: String) {
        if (code == "auto") return
        prefs.edit().putString("target", code).apply()
        _uiState.update { it.copy(target = code) }
    }

    fun onMode(mode: TranslationMode) {
        prefs.edit().putString("mode", mode.name).apply()
        _uiState.update { it.copy(mode = mode) }
    }

    fun swap() {
        _uiState.update { state ->
            val resolved = if (state.source == "auto") LanguageDetector.detect(state.input).code else state.source
            state.copy(
                source = state.target,
                target = resolved,
                status = "IDIOMAS INTERCAMBIADOS",
            )
        }
    }

    fun translate(context: Context) {
        if (_uiState.value.busy) return
        val appContext = context.applicationContext
        val snapshot = _uiState.value
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    busy = true,
                    status = "TRADUCIENDO...",
                    error = null,
                    note = null,
                    output = "",
                    detected = "",
                    provider = null,
                    confidence = 0f,
                )
            }
            try {
                val result = TranslationEngine.translate(
                    context = appContext,
                    text = snapshot.input,
                    sourceCode = snapshot.source,
                    targetCode = snapshot.target,
                    mode = snapshot.mode,
                )
                val translated = result.text.trim()
                val detectedLabel = result.detectedCode?.let(Languages::label)
                    ?: if (snapshot.source == "auto") preview(snapshot.input) else ""
                val message = when {
                    result.error != null -> "ERROR: ${result.error}"
                    translated.isBlank() -> "SIN RESULTADO"
                    else -> "LISTO • ${result.provider.label}"
                }
                if (result.error?.contains("modelo de IA local", ignoreCase = true) == true) {
                    refreshModels()
                }
                _uiState.update { state ->
                    state.copy(
                        busy = false,
                        output = translated,
                        detected = detectedLabel,
                        provider = result.provider,
                        confidence = result.confidence,
                        note = result.note,
                        error = result.error,
                        status = message,
                        history = if (translated.isNotEmpty()) {
                            listOf(
                                HistoryItem(
                                    id = nextId++,
                                    source = result.sourceCode,
                                    target = result.targetCode,
                                    input = snapshot.input.trim(),
                                    output = translated,
                                    provider = result.provider,
                                ),
                            ) + state.history
                        } else {
                            state.history
                        },
                    )
                }
            } catch (e: Exception) {
                val message = e.message?.takeIf { it.isNotBlank() } ?: "Error inesperado"
                _uiState.update {
                    it.copy(
                        busy = false,
                        output = "",
                        error = message,
                        status = "ERROR: $message",
                    )
                }
            }
        }
    }

    fun downloadModel(modelId: String) {
        if (downloadJob?.isActive == true) return
        val context = getApplication<Application>()
        val info = LocalModels.catalog.firstOrNull { it.id == modelId } ?: return
        downloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    download = ModelDownload(info.id, info.name, 0, info.sizeBytes),
                    status = "DESCARGANDO ${info.name.uppercase()}...",
                )
            }
            var lastReported = 0L
            try {
                LocalModels.download(context, info) { downloaded, total ->
                    val now = System.currentTimeMillis()
                    val finished = total > 0 && downloaded >= total
                    if (finished || downloaded - lastReported >= 1_000_000L || lastReported == 0L) {
                        lastReported = downloaded
                        _uiState.update { state ->
                            state.copy(
                                download = state.download?.copy(
                                    downloaded = downloaded,
                                    total = total,
                                ),
                            )
                        }
                    }
                }
                refreshModels()
                _uiState.update {
                    it.copy(
                        download = null,
                        status = "MODELO LISTO • ${info.name.uppercase()}",
                        note = "Ya puedes traducir sin conexión con IA LOCAL.",
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(download = null, status = "DESCARGA CANCELADA") }
                throw e
            } catch (e: Exception) {
                val message = e.message?.takeIf { it.isNotBlank() } ?: "No se pudo descargar el modelo."
                _uiState.update {
                    it.copy(
                        download = it.download?.copy(error = message),
                        status = "ERROR: $message",
                    )
                }
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _uiState.update { it.copy(download = null, status = "DESCARGA CANCELADA") }
    }

    fun dismissDownloadError() {
        _uiState.update { it.copy(download = null) }
    }

    fun selectModel(modelId: String) {
        val context = getApplication<Application>()
        if (modelId.startsWith("file:")) {
            val file = File(modelId.removePrefix("file:"))
            if (file.isFile) LocalModels.setSelectedFile(context, file)
        } else {
            LocalModels.catalog.firstOrNull { it.id == modelId }?.let {
                LocalModels.setSelected(context, it)
            }
        }
        refreshModels()
    }

    fun deleteModel(modelId: String) {
        val context = getApplication<Application>()
        val file = if (modelId.startsWith("file:")) {
            File(modelId.removePrefix("file:"))
        } else {
            LocalModels.catalog.firstOrNull { it.id == modelId }?.let { LocalModels.fileFor(context, it) }
        } ?: return
        if (LocalModels.delete(context, file)) {
            refreshModels()
            _uiState.update { it.copy(status = "MODELO BORRADO") }
        } else {
            _uiState.update { it.copy(error = "No se pudo borrar el modelo.") }
        }
    }

    fun importModel(uri: Uri) {
        val context = getApplication<Application>()
        viewModelScope.launch {
            _uiState.update { it.copy(importing = true, error = null) }
            try {
                val file = LocalModels.importFromUri(context, uri)
                LocalModels.setSelectedFile(context, file)
                refreshModels()
                _uiState.update {
                    it.copy(
                        importing = false,
                        status = "MODELO IMPORTADO • ${LocalModels.nameFor(context, file).uppercase()}",
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        importing = false,
                        error = e.message ?: "No se pudo importar el modelo.",
                    )
                }
            }
        }
    }

    fun clear() {
        _uiState.update {
            it.copy(
                input = "",
                output = "",
                detectedPreview = "",
                detected = "",
                provider = null,
                confidence = 0f,
                note = null,
                error = null,
                status = "BÚFER LIMPIO",
            )
        }
    }

    fun copy(context: Context) {
        val output = _uiState.value.output
        if (output.isBlank()) {
            notify(context, "SIN RESULTADO PARA COPIAR")
            return
        }
        val copied = runCatching {
            val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: error("Portapapeles no disponible")
            manager.setPrimaryClip(ClipData.newPlainText("NEONTRANSLATE", output))
        }.isSuccess
        if (copied) {
            notify(context, "RESULTADO COPIADO")
        } else {
            _uiState.update { it.copy(error = "No se pudo copiar el resultado.") }
            notify(context, "NO SE PUDO COPIAR")
        }
    }

    fun share(context: Context) {
        val output = _uiState.value.output
        if (output.isBlank()) {
            notify(context, "SIN RESULTADO PARA COMPARTIR")
            return
        }
        val shared = runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, output)
            }
            context.startActivity(Intent.createChooser(intent, "Compartir traducción"))
        }.isSuccess
        if (shared) {
            notify(context, "COMPARTIENDO RESULTADO")
        } else {
            _uiState.update { it.copy(error = "No se pudo compartir el resultado.") }
            notify(context, "NO SE PUDO COMPARTIR")
        }
    }

    fun removeHistory(id: Long) {
        _uiState.update {
            it.copy(
                history = it.history.filterNot { item -> item.id == id },
                status = "ENTRADA ELIMINADA",
            )
        }
    }

    fun clearHistory() {
        _uiState.update { it.copy(history = emptyList(), status = "HISTORIAL BORRADO") }
    }

    private fun preview(value: String): String =
        if (value.isBlank()) "" else Languages.label(LanguageDetector.detect(value).code)

    private fun notify(context: Context, message: String) {
        _uiState.update { it.copy(status = message) }
        runCatching { Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
    }
}
