package com.apkscode.neontranslate.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apkscode.neontranslate.data.LanguageDetector
import com.apkscode.neontranslate.data.Languages
import com.apkscode.neontranslate.data.TranslationEngine
import com.apkscode.neontranslate.data.TranslationMode
import com.apkscode.neontranslate.data.TranslationProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HistoryItem(
    val id: Long,
    val source: String,
    val target: String,
    val input: String,
    val output: String,
    val provider: TranslationProvider,
)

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
)

class TranslateViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(TranslateUiState())
    val uiState: StateFlow<TranslateUiState> = _uiState.asStateFlow()

    private var nextId = 0L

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
        _uiState.update { it.copy(source = code) }
    }

    fun onTarget(code: String) {
        if (code == "auto") return
        _uiState.update { it.copy(target = code) }
    }

    fun onMode(mode: TranslationMode) {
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
