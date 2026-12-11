package com.apkscode.neontranslate.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.apkscode.neontranslate.R
import com.apkscode.neontranslate.LocaleHelper
import com.apkscode.neontranslate.ai.LiteRtTranslator
import com.apkscode.neontranslate.ai.LocalModelInfo
import com.apkscode.neontranslate.ai.LocalModels
import com.apkscode.neontranslate.data.HistoryStore
import com.apkscode.neontranslate.data.LanguageDetector
import com.apkscode.neontranslate.data.Languages
import com.apkscode.neontranslate.data.MlKitTranslator
import com.apkscode.neontranslate.data.TranslationEngine
import com.apkscode.neontranslate.data.TranslationHistoryItem
import com.apkscode.neontranslate.data.TranslationMode
import com.apkscode.neontranslate.data.TranslationProvider
import com.apkscode.neontranslate.ocr.ImageTextRecognizer
import com.apkscode.neontranslate.voice.VoiceFailure
import com.apkscode.neontranslate.voice.VoiceModels
import com.apkscode.neontranslate.voice.VoiceOption
import com.apkscode.neontranslate.voice.VoiceSpeaker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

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
    val history: List<TranslationHistoryItem> = emptyList(),
    val detectedPreview: String = "",
    val hasLocalModel: Boolean = false,
    val activeModelName: String = "",
    val models: List<ModelUi> = emptyList(),
    val download: ModelDownload? = null,
    val importing: Boolean = false,
    val speaking: Boolean = false,
    val listening: Boolean = false,
    val autoSpeak: Boolean = false,
    val voiceError: String? = null,
    val micBlocked: Boolean = false,
    val voices: List<VoiceOption> = emptyList(),
    val voicesLoading: Boolean = false,
    val voiceName: String = "",
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val neuralInstalled: Boolean = false,
    val neuralEnabled: Boolean = true,
    val neuralDownload: ModelDownload? = null,
)

class TranslateViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(TranslateUiState())
    val uiState: StateFlow<TranslateUiState> = _uiState.asStateFlow()

    private var nextId = 1L
    private var downloadJob: Job? = null
    private var neuralJob: Job? = null
    private val prefs = application.getSharedPreferences("neontranslate", Context.MODE_PRIVATE)
    private val historyStore = HistoryStore(application)
    private var voiceSpeaker: VoiceSpeaker? = null
    private var recognizer: SpeechRecognizer? = null
    private var voiceSpeakPending = false
    private val mainHandler = Handler(Looper.getMainLooper())

    private fun str(@StringRes id: Int, vararg args: Any): String =
        LocaleHelper.wrap(getApplication()).getString(id, *args)

    private fun providerLabelRes(provider: TranslationProvider): Int = when (provider) {
        TranslationProvider.ONLINE -> R.string.provider_online
        TranslationProvider.MLKIT -> R.string.provider_mlkit
        TranslationProvider.DEVICE -> R.string.provider_device
        TranslationProvider.LOCAL_AI -> R.string.provider_local_ai
        TranslationProvider.DICTIONARY -> R.string.provider_dictionary
    }

    init {
        val source = prefs.getString("source", "auto") ?: "auto"
        val target = prefs.getString("target", "es") ?: "es"
        val mode = runCatching {
            TranslationMode.valueOf(prefs.getString("mode", TranslationMode.AUTO.name)!!)
        }.getOrDefault(TranslationMode.AUTO)
        val autoSpeak = prefs.getBoolean("auto_speak", false)
        val savedHistory = historyStore.load()
        nextId = (savedHistory.maxOfOrNull { it.id } ?: 0L) + 1
        _uiState.update {
            it.copy(
                history = savedHistory,
                source = if (Languages.isSupported(source)) source else "auto",
                target = if (Languages.isSupported(target) && target != "auto") target else "es",
                mode = mode,
                autoSpeak = autoSpeak,
                voiceName = prefs.getString("voice_name", "") ?: "",
                speechRate = prefs.getFloat("speech_rate", 1.0f).coerceIn(0.5f, 2.0f),
                speechPitch = prefs.getFloat("speech_pitch", 1.0f).coerceIn(0.5f, 2.0f),
            )
        }
        refreshModels()
        refreshNeural()
        if (mode == TranslationMode.LOCAL_AI) warmUpModel()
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
                        description = str(R.string.imported_desc),
                        badge = str(R.string.badge_imported),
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

    private fun refreshNeural() {
        val context = getApplication<Application>()
        _uiState.update {
            it.copy(
                neuralInstalled = VoiceModels.isInstalled(context),
                neuralEnabled = VoiceModels.enabled(context),
            )
        }
    }

    fun downloadNeuralVoice() {
        if (neuralJob?.isActive == true) return
        val context = getApplication<Application>()
        val info = VoiceModels.kokoro
        neuralJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    neuralDownload = ModelDownload(info.id, info.name, 0, info.sizeBytes),
                    status = str(R.string.fmt_vm_downloading, info.name.uppercase()),
                )
            }
            var lastReported = 0L
            try {
                VoiceModels.download(context) { downloaded, total ->
                    val now = System.currentTimeMillis()
                    val finished = total > 0 && downloaded >= total
                    if (finished || downloaded - lastReported >= 1_000_000L || lastReported == 0L) {
                        lastReported = downloaded
                        _uiState.update { state ->
                            state.copy(
                                neuralDownload = state.neuralDownload?.copy(
                                    downloaded = downloaded,
                                    total = total,
                                ),
                            )
                        }
                    }
                }
                VoiceModels.setEnabled(context, true)
                refreshNeural()
                _uiState.update {
                    it.copy(
                        neuralDownload = null,
                        status = str(R.string.fmt_vm_model_ready, info.name.uppercase()),
                        note = str(R.string.neural_ready_note),
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update {
                    it.copy(neuralDownload = null, status = str(R.string.vm_download_cancelled))
                }
                throw e
            } catch (e: Exception) {
                val message = e.message?.takeIf { it.isNotBlank() } ?: str(R.string.vm_download_failed)
                _uiState.update {
                    it.copy(
                        neuralDownload = it.neuralDownload?.copy(error = message),
                        status = str(R.string.fmt_vm_error, message),
                    )
                }
            }
        }
    }

    fun cancelNeuralDownload() {
        neuralJob?.cancel()
        neuralJob = null
        _uiState.update {
            it.copy(neuralDownload = null, status = str(R.string.vm_download_cancelled))
        }
    }

    fun dismissNeuralDownloadError() {
        _uiState.update { it.copy(neuralDownload = null) }
    }

    fun deleteNeuralVoice() {
        val context = getApplication<Application>()
        if (VoiceModels.delete(context)) {
            refreshNeural()
            _uiState.update { it.copy(status = str(R.string.vm_model_deleted)) }
        } else {
            _uiState.update { it.copy(error = str(R.string.vm_model_delete_failed)) }
        }
    }

    fun toggleNeural() {
        val context = getApplication<Application>()
        val value = !_uiState.value.neuralEnabled
        VoiceModels.setEnabled(context, value)
        _uiState.update { it.copy(neuralEnabled = value) }
    }

    fun installTtsData(context: Context) {
        val intent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(intent) }.isFailure) {
            openTtsSettings(context)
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

    /** Texto recibido desde otra app (menú "Traducir" al seleccionar texto o compartir). */
    fun receiveExternalText(context: Context, text: String) {
        val value = text.trim().take(5000)
        if (value.isEmpty()) return
        onInput(value)
        translate(context.applicationContext)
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
        if (mode == TranslationMode.LOCAL_AI) warmUpModel()
    }

    fun swap() {
        _uiState.update { state ->
            val resolved = if (state.source == "auto") LanguageDetector.detect(state.input).code else state.source
            state.copy(
                source = state.target,
                target = resolved,
                status = str(R.string.vm_swapped),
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
                    status = str(R.string.vm_translating),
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
                    result.error != null -> str(R.string.fmt_vm_error, result.error)
                    translated.isBlank() -> str(R.string.vm_no_result)
                    else -> str(R.string.fmt_vm_done, str(providerLabelRes(result.provider)))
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
                                TranslationHistoryItem(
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
                if (translated.isNotEmpty()) persistHistory()
                val shouldSpeak = voiceSpeakPending || snapshot.autoSpeak
                voiceSpeakPending = false
                if (shouldSpeak && result.error == null && translated.isNotEmpty()) {
                    speaker(appContext).speak(
                        text = translated,
                        languageTag = result.targetCode,
                        rate = snapshot.speechRate,
                        pitch = snapshot.speechPitch,
                        voiceName = snapshot.voiceName,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                voiceSpeakPending = false
                val message = e.message?.takeIf { it.isNotBlank() } ?: str(R.string.vm_unexpected)
                _uiState.update {
                    it.copy(
                        busy = false,
                        output = "",
                        error = message,
                        status = str(R.string.fmt_vm_error, message),
                    )
                }
            }
        }
    }

    fun translateImage(context: Context, uri: Uri) {
        if (_uiState.value.busy) return
        val appContext = context.applicationContext
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    busy = true,
                    error = null,
                    note = null,
                    output = "",
                    detected = "",
                    status = str(R.string.vm_ocr_reading),
                )
            }
            try {
                val text = ImageTextRecognizer.recognize(appContext, uri).trim()
                if (text.isBlank()) {
                    _uiState.update {
                        it.copy(
                            busy = false,
                            error = str(R.string.vm_ocr_empty),
                            status = str(R.string.vm_ocr_empty_status),
                        )
                    }
                    return@launch
                }
                _uiState.update {
                    it.copy(
                        input = text,
                        source = "auto",
                        detectedPreview = preview(text),
                        busy = false,
                        status = str(R.string.vm_ocr_done),
                    )
                }
                translate(appContext)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = e.message?.takeIf { it.isNotBlank() } ?: str(R.string.vm_ocr_failed)
                _uiState.update {
                    it.copy(
                        busy = false,
                        error = message,
                        status = str(R.string.vm_ocr_failed_status),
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
                    status = str(R.string.fmt_vm_downloading, info.name.uppercase()),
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
                warmUpModel()
                _uiState.update {
                    it.copy(
                        download = null,
                        status = str(R.string.fmt_vm_model_ready, info.name.uppercase()),
                        note = str(R.string.vm_model_ready_note),
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(download = null, status = str(R.string.vm_download_cancelled)) }
                throw e
            } catch (e: Exception) {
                val message = e.message?.takeIf { it.isNotBlank() } ?: str(R.string.vm_download_failed)
                _uiState.update {
                    it.copy(
                        download = it.download?.copy(error = message),
                        status = str(R.string.fmt_vm_error, message),
                    )
                }
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _uiState.update { it.copy(download = null, status = str(R.string.vm_download_cancelled)) }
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
        TranslationEngine.clearCache()
        refreshModels()
        warmUpModel()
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
            _uiState.update { it.copy(status = str(R.string.vm_model_deleted)) }
        } else {
            _uiState.update { it.copy(error = str(R.string.vm_model_delete_failed)) }
        }
    }

    fun importModel(uri: Uri) {
        val context = getApplication<Application>()
        viewModelScope.launch {
            _uiState.update { it.copy(importing = true, error = null) }
            try {
                val file = LocalModels.importFromUri(context, uri)
                LocalModels.setSelectedFile(context, file)
                TranslationEngine.clearCache()
                refreshModels()
                warmUpModel()
                _uiState.update {
                    it.copy(
                        importing = false,
                        status = str(R.string.fmt_vm_model_imported, LocalModels.nameFor(context, file).uppercase()),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        importing = false,
                        error = e.message ?: str(R.string.vm_model_import_failed),
                    )
                }
            }
        }
    }

    private fun warmUpModel() {
        val context = getApplication<Application>()
        val file = LocalModels.activeModel(context) ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { LiteRtTranslator.warmUp(context.applicationContext, file) }
        }
    }

    private fun speaker(context: Context): VoiceSpeaker =
        voiceSpeaker ?: VoiceSpeaker(context.applicationContext) { speaking, failure ->
            _uiState.update {
                it.copy(
                    speaking = speaking,
                    voiceError = when {
                        failure != null -> str(voiceFailureRes(failure))
                        speaking -> null
                        else -> it.voiceError
                    },
                )
            }
        }.also { voiceSpeaker = it }

    private fun voiceFailureRes(failure: VoiceFailure): Int = when (failure) {
        VoiceFailure.ENGINE_UNAVAILABLE -> R.string.vm_tts_unavailable
        VoiceFailure.PLAYBACK_FAILED -> R.string.vm_tts_play_failed
        VoiceFailure.LANGUAGE_UNAVAILABLE -> R.string.vm_tts_lang_missing
    }

    fun loadVoices(context: Context) {
        _uiState.update { it.copy(voicesLoading = true) }
        speaker(context).loadVoices { list ->
            _uiState.update { it.copy(voices = list, voicesLoading = false) }
        }
    }

    fun onVoiceSelected(name: String) {
        if (name.isNotBlank()) VoiceModels.setKawaii(getApplication<Application>(), false)
        prefs.edit().putString("voice_name", name).apply()
        _uiState.update { it.copy(voiceName = name) }
    }

    fun onSpeechRate(value: Float) {
        val rate = value.coerceIn(0.5f, 2.0f)
        prefs.edit().putFloat("speech_rate", rate).apply()
        _uiState.update { it.copy(speechRate = rate) }
    }

    fun onSpeechPitch(value: Float) {
        val pitch = value.coerceIn(0.5f, 2.0f)
        prefs.edit().putFloat("speech_pitch", pitch).apply()
        _uiState.update { it.copy(speechPitch = pitch) }
    }

    fun speak(context: Context) {
        val state = _uiState.value
        if (state.output.isBlank()) {
            _uiState.update { it.copy(voiceError = str(R.string.vm_no_result_speak)) }
            return
        }
        speaker(context).speak(
            text = state.output,
            languageTag = state.target,
            rate = state.speechRate,
            pitch = state.speechPitch,
            voiceName = state.voiceName,
        )
    }

    fun applyKawaiiVoice(context: Context) {
        // Voz neuronal joven y brillante + un toque suave de tono (antes 1.55 sonaba a ardilla).
        VoiceModels.setKawaii(context, true)
        onVoiceSelected("")
        onSpeechRate(VoiceModels.KAWAII_RATE)
        onSpeechPitch(VoiceModels.KAWAII_PITCH)
        _uiState.update { it.copy(status = str(R.string.vm_kawaii_on)) }
        testVoice(context)
    }

    fun testVoice(context: Context) {
        val state = _uiState.value
        val sample = state.output.trim().ifBlank { str(R.string.voice_sample) }
        speaker(context).speak(
            text = sample,
            languageTag = state.target,
            rate = state.speechRate,
            pitch = state.speechPitch,
            voiceName = state.voiceName,
        )
    }

    fun stopSpeaking() {
        voiceSpeaker?.stop()
    }

    fun toggleAutoSpeak() {
        val value = !_uiState.value.autoSpeak
        prefs.edit().putBoolean("auto_speak", value).apply()
        _uiState.update { it.copy(autoSpeak = value) }
    }

    fun openTtsSettings(context: Context) {
        val candidates = listOf(
            Intent("com.android.settings.TTS_SETTINGS"),
            Intent(android.provider.Settings.ACTION_VOICE_INPUT_SETTINGS),
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
        _uiState.update { it.copy(voiceError = str(R.string.vm_settings_unavailable)) }
    }

    fun openAppSettings(context: Context) {
        val intent = Intent(
            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun onVoicePermissionDenied() {
        _uiState.update {
            it.copy(
                listening = false,
                micBlocked = true,
                voiceError = str(R.string.vm_mic_denied),
                status = str(R.string.vm_mic_denied_status),
            )
        }
    }

    fun startVoiceInput(context: Context) {
        if (_uiState.value.busy) return
        val appContext = context.applicationContext
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            _uiState.update {
                it.copy(voiceError = str(R.string.vm_no_recognizer))
            }
            return
        }
        stopSpeaking()
        _uiState.update { it.copy(micBlocked = false) }
        launchRecognizer(appContext, offline = true, allowOnlineRetry = true)
    }

    private fun launchRecognizer(
        appContext: Context,
        offline: Boolean,
        allowOnlineRetry: Boolean,
    ) {
        runCatching { recognizer?.destroy() }
        recognizer = null
        val state = _uiState.value
        val locale = if (state.source != "auto") {
            Locale.forLanguageTag(state.source)
        } else {
            Locale.getDefault()
        }
        val hint = Languages.promptName(state.source.takeIf { it != "auto" } ?: locale.language)
        val engine = runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }
            .getOrNull()
        if (engine == null) {
            _uiState.update {
                it.copy(
                    listening = false,
                    voiceError = str(R.string.vm_voice_start_failed),
                    status = str(R.string.vm_voice_unavailable),
                )
            }
            return
        }
        recognizer = engine
        engine.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _uiState.update {
                    it.copy(
                        listening = true,
                        micBlocked = false,
                        voiceError = null,
                        status = str(R.string.vm_voice_listening),
                    )
                }
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                _uiState.update { it.copy(status = str(R.string.vm_voice_processing)) }
            }

            override fun onError(error: Int) {
                releaseRecognizer(engine)
                if (allowOnlineRetry && offline && error.isOfflineRetryable()) {
                    _uiState.update {
                        it.copy(listening = false, status = str(R.string.vm_voice_retrying))
                    }
                    mainHandler.postDelayed(
                        { launchRecognizer(appContext, offline = false, allowOnlineRetry = false) },
                        250L,
                    )
                    return
                }
                val blocked = error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
                val message = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> str(R.string.vm_voice_no_match)
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> str(R.string.vm_voice_timeout)
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        str(R.string.vm_mic_denied)
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        str(R.string.vm_voice_network)
                    SpeechRecognizer.ERROR_AUDIO -> str(R.string.vm_voice_audio)
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> str(R.string.vm_voice_busy)
                    SpeechRecognizer.ERROR_SERVER -> str(R.string.vm_voice_server)
                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                        str(R.string.fmt_vm_voice_lang_unsupported, hint)
                    else -> str(R.string.vm_voice_failed)
                }
                _uiState.update {
                    it.copy(
                        listening = false,
                        micBlocked = blocked,
                        voiceError = message,
                        status = str(R.string.fmt_vm_voice_status, message),
                    )
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults?.bestVoiceResult() ?: return
                _uiState.update {
                    it.copy(input = text, detectedPreview = preview(text))
                }
            }

            override fun onResults(results: Bundle?) {
                releaseRecognizer(engine)
                val text = results?.bestVoiceResult()
                if (text.isNullOrBlank()) {
                    _uiState.update {
                        it.copy(
                            listening = false,
                            voiceError = str(R.string.vm_voice_no_match),
                        )
                    }
                    return
                }
                _uiState.update {
                    it.copy(
                        input = text,
                        detectedPreview = preview(text),
                        listening = false,
                        voiceError = null,
                        status = str(R.string.vm_voice_recognized),
                    )
                }
                voiceSpeakPending = true
                translate(appContext)
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale.toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, locale.toLanguageTag())
            if (Build.VERSION.SDK_INT >= 34 && state.source == "auto") {
                putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION, true)
                // Con "auto" el reconocedor suponía el idioma de la app y escribía palabras
                // equivocadas: le damos los idiomas probables (app, destino, inglés).
                val allowed = arrayListOf(locale.toLanguageTag(), state.target, "en-US")
                    .filter { it.isNotBlank() && it != "auto" }
                    .distinct()
                putStringArrayListExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_DETECTION_ALLOWED_LANGUAGES,
                    ArrayList(allowed),
                )
            }
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, offline)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 900L)
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                600L,
            )
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 700L)
        }
        runCatching { engine.startListening(intent) }.onFailure {
            releaseRecognizer(engine)
            _uiState.update {
                it.copy(
                    listening = false,
                    voiceError = str(R.string.vm_voice_start_failed),
                    status = str(R.string.vm_voice_unavailable),
                )
            }
        }
    }

    private fun releaseRecognizer(engine: SpeechRecognizer) {
        runCatching { engine.destroy() }
        if (recognizer === engine) recognizer = null
    }

    private fun Int.isOfflineRetryable(): Boolean = when (this) {
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        SpeechRecognizer.ERROR_SERVER,
        SpeechRecognizer.ERROR_CLIENT,
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> true
        else -> false
    }

    private fun Bundle.bestVoiceResult(): String? =
        getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?.firstOrNull { it.isNotBlank() }
            ?.trim()

    override fun onCleared() {
        mainHandler.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        recognizer = null
        voiceSpeaker?.shutdown()
        voiceSpeaker = null
        MlKitTranslator.closeAll()
        LiteRtTranslator.close()
        TranslationEngine.clearCache()
        super.onCleared()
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
                status = str(R.string.vm_buffer_clear),
            )
        }
    }

    fun copy(context: Context) {
        val output = _uiState.value.output
        if (output.isBlank()) {
            notify(context, str(R.string.vm_nothing_copy))
            return
        }
        val copied = runCatching {
            val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: error("Portapapeles no disponible")
            manager.setPrimaryClip(ClipData.newPlainText("NEONTRANSLATE", output))
        }.isSuccess
        if (copied) {
            notify(context, str(R.string.vm_copied))
        } else {
            _uiState.update { it.copy(error = str(R.string.vm_copy_failed_msg)) }
            notify(context, str(R.string.vm_copy_failed))
        }
    }

    fun share(context: Context) {
        val output = _uiState.value.output
        if (output.isBlank()) {
            notify(context, str(R.string.vm_nothing_share))
            return
        }
        val shared = runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, output)
            }
            context.startActivity(Intent.createChooser(intent, str(R.string.share_chooser)))
        }.isSuccess
        if (shared) {
            notify(context, str(R.string.vm_sharing))
        } else {
            _uiState.update { it.copy(error = str(R.string.vm_share_failed_msg)) }
            notify(context, str(R.string.vm_share_failed))
        }
    }

    fun removeHistory(id: Long) {
        _uiState.update {
            it.copy(
                history = it.history.filterNot { item -> item.id == id },
                status = str(R.string.vm_entry_deleted),
            )
        }
        persistHistory()
    }

    fun clearHistory() {
        _uiState.update { it.copy(history = emptyList(), status = str(R.string.vm_history_cleared)) }
        persistHistory()
    }

    private fun persistHistory() {
        val snapshot = _uiState.value.history
        viewModelScope.launch(Dispatchers.IO) {
            historyStore.save(snapshot)
        }
    }

    private fun preview(value: String): String =
        if (value.isBlank()) "" else Languages.label(LanguageDetector.detect(value).code)

    private fun notify(context: Context, message: String) {
        _uiState.update { it.copy(status = message) }
        runCatching { Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
    }
}
