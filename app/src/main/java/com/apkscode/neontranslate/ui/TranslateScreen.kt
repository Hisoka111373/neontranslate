package com.apkscode.neontranslate.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.apkscode.neontranslate.BuildConfig
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apkscode.neontranslate.R
import com.apkscode.neontranslate.ai.LocalModels
import com.apkscode.neontranslate.data.Language
import com.apkscode.neontranslate.data.Languages
import com.apkscode.neontranslate.data.TranslationEngine
import com.apkscode.neontranslate.data.TranslationMode
import com.apkscode.neontranslate.data.TranslationProvider
import com.apkscode.neontranslate.ui.theme.AppSettings
import com.apkscode.neontranslate.ui.theme.LocalNeon
import com.apkscode.neontranslate.ui.theme.NeonAppearance
import com.apkscode.neontranslate.ui.theme.NeonColorTheme
import com.apkscode.neontranslate.ui.theme.NeonPalette
import com.apkscode.neontranslate.voice.NeuralVoice
import com.apkscode.neontranslate.voice.VoiceModels
import com.apkscode.neontranslate.voice.VoiceOption

private val NeonBg: Color
    @Composable
    get() = LocalNeon.current.background
private val NeonPanel: Color
    @Composable
    get() = LocalNeon.current.panel
private val NeonPanelAlt: Color
    @Composable
    get() = LocalNeon.current.panelAlt
private val NeonCyan: Color
    @Composable
    get() = LocalNeon.current.primary
private val NeonMagenta: Color
    @Composable
    get() = LocalNeon.current.secondary
private val NeonGreen: Color
    @Composable
    get() = LocalNeon.current.tertiary
private val NeonDim: Color
    @Composable
    get() = LocalNeon.current.dim
private val NeonDanger: Color
    @Composable
    get() = LocalNeon.current.danger
private val NeonText: Color
    @Composable
    get() = LocalNeon.current.text
private val NeonOutline: Color
    @Composable
    get() = LocalNeon.current.outline
private val NeonMono = TextStyle(fontFamily = FontFamily.Monospace)

private val AppLanguageOptions = listOf(
    "" to R.string.lang_system,
    "es" to R.string.lang_name_es,
    "en" to R.string.lang_name_en,
    "ja" to R.string.lang_name_ja,
    "zh" to R.string.lang_name_zh,
    "de" to R.string.lang_name_de,
    "fr" to R.string.lang_name_fr,
    "pt" to R.string.lang_name_pt,
    "it" to R.string.lang_name_it,
    "ru" to R.string.lang_name_ru,
    "ko" to R.string.lang_name_ko,
    "ar" to R.string.lang_name_ar,
    "hi" to R.string.lang_name_hi,
    "tr" to R.string.lang_name_tr,
)

@Composable
private fun languageLabel(code: String): String =
    if (code == "auto") stringResource(R.string.label_auto_detect) else Languages.label(code)

@Composable
private fun modeLabel(mode: TranslationMode): String = when (mode) {
    TranslationMode.AUTO -> stringResource(R.string.mode_auto)
    TranslationMode.ONLINE -> stringResource(R.string.mode_online)
    TranslationMode.OFFLINE -> stringResource(R.string.mode_offline)
    TranslationMode.LOCAL_AI -> stringResource(R.string.mode_local_ai)
}

@Composable
private fun providerLabel(provider: TranslationProvider): String = when (provider) {
    TranslationProvider.ONLINE -> stringResource(R.string.provider_online)
    TranslationProvider.MLKIT -> stringResource(R.string.provider_mlkit)
    TranslationProvider.DEVICE -> stringResource(R.string.provider_device)
    TranslationProvider.LOCAL_AI -> stringResource(R.string.provider_local_ai)
    TranslationProvider.DICTIONARY -> stringResource(R.string.provider_dictionary)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslateScreen(
    vm: TranslateViewModel,
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    var showModels by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showVoice by remember { mutableStateOf(false) }
    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) vm.startVoiceInput(context) else vm.onVoicePermissionDenied()
    }
    val requestMic = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            vm.startVoiceInput(context)
        } else {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) vm.translateImage(context, uri)
    }

    if (showModels) {
        ModelSheet(
            state = state,
            vm = vm,
            onDismiss = { showModels = false },
            onSystemSettings = {
                val intent = TranslationEngine.modelSettingsIntent(context)
                if (intent != null) {
                    runCatching {
                        context.startIntentSender(intent.intentSender, null, 0, 0, 0)
                    }
                }
            },
        )
    }

    if (showSettings) {
        SettingsSheet(
            settings = settings,
            onSettingsChange = onSettingsChange,
            onDismiss = { showSettings = false },
        )
    }

    if (showVoice) {
        VoiceSheet(
            state = state,
            onSelect = vm::onVoiceSelected,
            onRate = vm::onSpeechRate,
            onPitch = vm::onSpeechPitch,
            onTest = { vm.testVoice(context) },
            onKawaii = { vm.applyKawaiiVoice(context) },
            onSystemSettings = { vm.openTtsSettings(context) },
            onInstallVoiceData = { vm.installTtsData(context) },
            onNeuralDownload = { vm.downloadNeuralVoice() },
            onNeuralCancel = { vm.cancelNeuralDownload() },
            onNeuralDelete = { vm.deleteNeuralVoice() },
            onNeuralToggle = { vm.toggleNeural() },
            onDismiss = { showVoice = false },
        )
    }

    Scaffold(
        containerColor = NeonBg,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = NeonMono.copy(
                            color = NeonCyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            letterSpacing = 2.sp,
                        ),
                    )
                },
                actions = {
                    IconButton(onClick = { showModels = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = stringResource(R.string.cd_ai_model),
                            tint = if (state.hasLocalModel) NeonGreen else NeonCyan,
                        )
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.cd_settings),
                            tint = NeonCyan,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NeonPanel,
                    titleContentColor = NeonCyan,
                    actionIconContentColor = NeonCyan,
                ),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.header_multimotor),
                style = NeonMono.copy(color = NeonDim, fontSize = 11.sp),
            )

            ModelSummary(
                state = state,
                onOpen = { showModels = true },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LanguageSelector(
                    label = stringResource(R.string.label_source),
                    selected = state.source,
                    options = listOf(Languages.AUTO) + Languages.ALL,
                    onSelect = vm::onSource,
                    modifier = Modifier.weight(1f),
                )
                LanguageSelector(
                    label = stringResource(R.string.label_target),
                    selected = state.target,
                    options = Languages.ALL,
                    onSelect = vm::onTarget,
                    modifier = Modifier.weight(1f),
                )
            }

            Text(
                text = stringResource(R.string.label_mode),
                style = NeonMono.copy(color = NeonMagenta, fontSize = 11.sp, letterSpacing = 1.sp),
            )
            ModeRow(
                modes = TranslationMode.entries.take(2),
                current = state.mode,
                enabled = !state.busy,
                onSelect = vm::onMode,
            )
            ModeRow(
                modes = TranslationMode.entries.drop(2),
                current = state.mode,
                enabled = !state.busy,
                onSelect = vm::onMode,
            )

            OutlinedButton(
                onClick = vm::swap,
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, NeonMagenta),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonMagenta),
            ) {
                Text(stringResource(R.string.btn_swap), style = NeonMono.copy(fontWeight = FontWeight.Bold))
            }

            OutlinedTextField(
                value = state.input,
                onValueChange = vm::onInput,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                label = { Text(stringResource(R.string.label_input)) },
                placeholder = {
                    Text(
                        text = stringResource(R.string.hint_input),
                        style = NeonMono.copy(color = NeonDim),
                    )
                },
                minLines = 5,
                textStyle = NeonMono,
                trailingIcon = {
                    IconButton(
                        onClick = requestMic,
                        enabled = !state.busy && !state.listening,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = stringResource(R.string.cd_dictate),
                            tint = if (state.listening) NeonGreen else NeonMagenta,
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                supportingText = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(
                                R.string.fmt_det,
                                state.detectedPreview.ifBlank { "—" },
                            ),
                            style = NeonMono.copy(color = NeonCyan, fontSize = 10.sp),
                        )
                        Text(
                            text = stringResource(R.string.fmt_chars, state.input.length),
                            style = NeonMono.copy(color = NeonDim, fontSize = 10.sp),
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = NeonOutline,
                    focusedLabelColor = NeonCyan,
                    cursorColor = NeonCyan,
                ),
            )

            Button(
                onClick = { vm.translate(context) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.busy && state.input.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonCyan,
                    contentColor = NeonBg,
                ),
            ) {
                Text(
                    text = if (state.busy) {
                        stringResource(R.string.btn_translating)
                    } else {
                        stringResource(R.string.btn_translate)
                    },
                    style = NeonMono.copy(fontWeight = FontWeight.Bold),
                )
            }

            OutlinedButton(
                onClick = requestMic,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.busy && !state.listening,
                border = BorderStroke(1.dp, NeonGreen),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonGreen),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (state.listening) {
                        stringResource(R.string.btn_listening)
                    } else {
                        stringResource(R.string.btn_speak_translate)
                    },
                    style = NeonMono.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }

            OutlinedButton(
                onClick = { imagePicker.launch("image/*") },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.busy && !state.listening,
                border = BorderStroke(1.dp, NeonCyan),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyan),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Image,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (state.busy) {
                        stringResource(R.string.btn_ocr_reading)
                    } else {
                        stringResource(R.string.btn_image)
                    },
                    style = NeonMono.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        if (state.speaking) vm.stopSpeaking() else vm.speak(context)
                    },
                    modifier = Modifier.weight(1f),
                    enabled = state.speaking || state.output.isNotBlank(),
                    border = BorderStroke(1.dp, NeonCyan),
                ) {
                    Icon(
                        imageVector = if (state.speaking) {
                            Icons.Rounded.Stop
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (state.speaking) {
                            stringResource(R.string.btn_stop)
                        } else {
                            stringResource(R.string.btn_listen)
                        },
                        style = NeonMono.copy(fontSize = 10.sp),
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
                OutlinedButton(
                    onClick = vm::toggleAutoSpeak,
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, NeonMagenta),
                ) {
                    Text(
                        text = stringResource(
                            R.string.fmt_auto_voice,
                            stringResource(if (state.autoSpeak) R.string.yes else R.string.no),
                        ),
                        style = NeonMono.copy(fontSize = 10.sp, color = NeonMagenta),
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    vm.loadVoices(context)
                    showVoice = true
                },
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, NeonGreen),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonGreen),
            ) {
                Icon(
                    imageVector = Icons.Rounded.RecordVoiceOver,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.fmt_voice, voiceSummary(state)),
                    style = NeonMono.copy(fontSize = 10.sp),
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }

            state.voiceError?.let { message ->
                Text(
                    text = stringResource(R.string.fmt_voice, message),
                    style = NeonMono.copy(color = NeonDanger, fontSize = 11.sp),
                )
                if (state.micBlocked) {
                    TextButton(onClick = { vm.openAppSettings(context) }) {
                        Text(
                            text = stringResource(R.string.btn_open_settings),
                            style = NeonMono.copy(color = NeonCyan, fontSize = 11.sp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = vm::clear,
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, NeonOutline),
                ) {
                    Text(stringResource(R.string.btn_clear), style = NeonMono.copy(fontSize = 10.sp))
                }
                OutlinedButton(
                    onClick = { vm.copy(context) },
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, NeonCyan),
                ) {
                    Text(stringResource(R.string.btn_copy), style = NeonMono.copy(fontSize = 10.sp))
                }
                OutlinedButton(
                    onClick = { vm.share(context) },
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, NeonMagenta),
                ) {
                    Text(stringResource(R.string.btn_share), style = NeonMono.copy(fontSize = 10.sp))
                }
            }

            if (state.status.isNotBlank()) {
                Text(
                    text = "> ${state.status}",
                    style = NeonMono.copy(color = NeonCyan, fontSize = 11.sp),
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = NeonPanel),
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.label_result),
                        style = NeonMono.copy(
                            color = NeonMagenta,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            letterSpacing = 2.sp,
                        ),
                    )
                    if (state.output.isEmpty()) {
                        Text(
                            text = stringResource(R.string.result_empty),
                            style = NeonMono.copy(color = NeonDim, fontSize = 13.sp),
                        )
                    } else {
                        Text(
                            text = state.output,
                            style = NeonMono.copy(color = NeonText, fontSize = 15.sp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        state.provider?.let { provider ->
                            Text(
                                text = providerLabel(provider),
                                style = NeonMono.copy(
                                    color = NeonBg,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                modifier = Modifier
                                    .background(providerColor(provider), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        if (state.detected.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.fmt_det, state.detected),
                                style = NeonMono.copy(color = NeonCyan, fontSize = 11.sp),
                            )
                        }
                        if (state.provider != null && state.confidence > 0f) {
                            Text(
                                text = stringResource(R.string.fmt_conf, (state.confidence * 100).toInt()),
                                style = NeonMono.copy(color = NeonCyan, fontSize = 11.sp),
                            )
                        }
                    }
                    state.note?.let {
                        Text(it, style = NeonMono.copy(color = NeonCyan, fontSize = 11.sp))
                    }
                    state.error?.let {
                        Text(it, style = NeonMono.copy(color = NeonDanger, fontSize = 12.sp))
                    }
                }
            }

            HistorySection(state = state, vm = vm)
        }
    }
}

@Composable
private fun providerColor(provider: TranslationProvider): Color = when (provider) {
    TranslationProvider.LOCAL_AI -> NeonGreen
    TranslationProvider.MLKIT -> NeonCyan
    TranslationProvider.DEVICE -> NeonCyan
    TranslationProvider.ONLINE -> NeonMagenta
    TranslationProvider.DICTIONARY -> NeonDim
}

@Composable
private fun ModelSummary(state: TranslateUiState, onOpen: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = NeonPanel),
        border = BorderStroke(1.dp, if (state.hasLocalModel) NeonGreen.copy(alpha = 0.7f) else NeonDim.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Translate,
                    contentDescription = null,
                    tint = if (state.hasLocalModel) NeonGreen else NeonDim,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            if (state.hasLocalModel) R.string.local_ai_active else R.string.local_ai_no_model,
                        ),
                        style = NeonMono.copy(
                            color = if (state.hasLocalModel) NeonGreen else NeonCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Text(
                        text = if (state.hasLocalModel) {
                            state.activeModelName
                        } else {
                            stringResource(R.string.local_ai_hint)
                        },
                        style = NeonMono.copy(color = NeonDim, fontSize = 10.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = onOpen) {
                    Text(
                        stringResource(R.string.btn_manage),
                        style = NeonMono.copy(fontSize = 10.sp, color = NeonCyan),
                    )
                }
            }
            state.download?.let { download ->
                if (download.error == null) {
                    LinearProgressIndicator(
                        progress = { download.fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = NeonGreen,
                        trackColor = NeonDim.copy(alpha = 0.2f),
                    )
                    Text(
                        text = stringResource(
                            R.string.fmt_downloading,
                            download.name.uppercase(),
                            LocalModels.humanSize(download.downloaded),
                            LocalModels.humanSize(download.total),
                        ),
                        style = NeonMono.copy(color = NeonCyan, fontSize = 10.sp),
                    )
                } else {
                    Text(
                        text = stringResource(R.string.fmt_download_error, download.error),
                        style = NeonMono.copy(color = NeonDanger, fontSize = 10.sp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeRow(
    modes: List<TranslationMode>,
    current: TranslationMode,
    enabled: Boolean,
    onSelect: (TranslationMode) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        modes.forEach { mode ->
            val selected = current == mode
            OutlinedButton(
                onClick = { onSelect(mode) },
                modifier = Modifier.weight(1f),
                enabled = enabled,
                border = BorderStroke(1.dp, if (selected) NeonCyan else NeonOutline),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (selected) NeonCyan else NeonDim,
                ),
            ) {
                Text(modeLabel(mode), style = NeonMono.copy(fontSize = 10.sp))
            }
        }
    }
}

@Composable
private fun LanguageSelector(
    label: String,
    selected: String,
    options: List<Language>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var show by remember { mutableStateOf(false) }
    OutlinedButton(
        onClick = { show = true },
        modifier = modifier.heightIn(min = 58.dp),
        border = BorderStroke(1.dp, NeonOutline),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = label,
                style = NeonMono.copy(color = NeonDim, fontSize = 9.sp, letterSpacing = 1.sp),
            )
            Text(
                text = languageLabel(selected),
                style = NeonMono.copy(color = NeonCyan, fontSize = 11.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (show) {
        LanguageDialog(
            title = label,
            selected = selected,
            options = options,
            onSelect = {
                onSelect(it)
                show = false
            },
            onDismiss = { show = false },
        )
    }
}

@Composable
private fun LanguageDialog(
    title: String,
    selected: String,
    options: List<Language>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, options) {
        if (query.isBlank()) {
            options
        } else {
            val q = query.trim().lowercase()
            options.filter {
                it.name.lowercase().contains(q) ||
                    it.code.lowercase().contains(q) ||
                    it.promptName.lowercase().contains(q)
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(R.string.fmt_pick, title),
                style = NeonMono.copy(color = NeonCyan, fontSize = 14.sp),
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_close), style = NeonMono.copy(color = NeonCyan))
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = {
                        Text(stringResource(R.string.hint_search_language), style = NeonMono.copy(color = NeonDim))
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    textStyle = NeonMono,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = NeonOutline,
                        cursorColor = NeonCyan,
                    ),
                )
                HorizontalDivider(color = NeonOutline.copy(alpha = 0.3f))
                LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                    items(items = filtered, key = { it.code }) { language ->
                        val active = language.code == selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(language.code) }
                                .background(if (active) NeonCyan.copy(alpha = 0.12f) else Color.Transparent)
                                .padding(horizontal = 10.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = if (language.code == "auto") {
                                    stringResource(R.string.auto_detect)
                                } else {
                                    language.name
                                },
                                style = NeonMono.copy(
                                    color = if (active) NeonCyan else NeonText,
                                    fontSize = 12.sp,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = if (language.code == "auto") {
                                    stringResource(R.string.label_auto)
                                } else {
                                    language.code.uppercase()
                                },
                                style = NeonMono.copy(color = NeonDim, fontSize = 10.sp),
                            )
                            if (active) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = NeonGreen,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        containerColor = NeonPanel,
    )
}

@Composable
private fun voiceSummary(state: TranslateUiState): String {
    if (state.voiceName.isBlank()) return stringResource(R.string.voice_auto_short)
    val voice = state.voices.firstOrNull { it.name == state.voiceName }
    return voice?.displayName ?: state.voiceName
}

@Composable
private fun voiceQualityLabel(quality: Int): String = when {
    quality >= 400 -> stringResource(R.string.voice_quality_high)
    quality >= 300 -> stringResource(R.string.voice_quality_mid)
    else -> stringResource(R.string.voice_quality_low)
}

@Composable
private fun VoiceListRow(
    title: String,
    subtitle: String,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (selected) NeonCyan.copy(alpha = 0.12f) else Color.Transparent)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = NeonMono.copy(
                    color = if (selected) NeonCyan else NeonText,
                    fontSize = 12.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = NeonMono.copy(color = NeonDim, fontSize = 9.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (badge != null) {
            Text(badge, style = NeonMono.copy(color = NeonMagenta, fontSize = 8.sp))
        }
        if (selected) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = NeonGreen,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun VoiceSectionHeader(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 8.dp),
        style = NeonMono.copy(
            color = NeonDim,
            fontSize = 9.sp,
            letterSpacing = 1.sp,
        ),
    )
}

@Composable
private fun NeuralVoicePanel(
    installed: Boolean,
    enabled: Boolean,
    download: ModelDownload?,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onToggle: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = NeonMagenta,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(R.string.neural_title),
                style = NeonMono.copy(
                    color = NeonMagenta,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 0.5.sp,
                ),
            )
        }
        Text(
            text = stringResource(R.string.neural_desc),
            style = NeonMono.copy(color = NeonDim, fontSize = 9.sp),
        )
        when {
            download != null -> {
                Text(
                    text = stringResource(
                        R.string.neural_downloading,
                        (download.fraction * 100).toInt(),
                    ),
                    style = NeonMono.copy(color = NeonCyan, fontSize = 10.sp),
                )
                LinearProgressIndicator(
                    progress = { download.fraction },
                    modifier = Modifier.fillMaxWidth(),
                    color = NeonCyan,
                    trackColor = NeonOutline.copy(alpha = 0.3f),
                )
                if (download.error != null) {
                    Text(
                        text = download.error,
                        style = NeonMono.copy(color = NeonDanger, fontSize = 9.sp),
                    )
                }
                TextButton(onClick = onCancel) {
                    Text(
                        text = stringResource(R.string.btn_cancel),
                        style = NeonMono.copy(color = NeonDanger, fontSize = 10.sp),
                    )
                }
            }

            installed -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.neural_use),
                        modifier = Modifier.weight(1f),
                        style = NeonMono.copy(color = NeonText, fontSize = 10.sp),
                    )
                    Switch(checked = enabled, onCheckedChange = { onToggle() })
                }
                OutlinedButton(
                    onClick = onDelete,
                    border = BorderStroke(1.dp, NeonDanger.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonDanger),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(R.string.neural_delete),
                        style = NeonMono.copy(fontSize = 9.sp),
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }

            else -> {
                OutlinedButton(
                    onClick = onDownload,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, NeonMagenta),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonMagenta),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Icon(
                        Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(R.string.neural_download),
                        style = NeonMono.copy(fontSize = 9.sp),
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoiceSheet(
    state: TranslateUiState,
    onSelect: (String) -> Unit,
    onRate: (Float) -> Unit,
    onPitch: (Float) -> Unit,
    onTest: () -> Unit,
    onKawaii: () -> Unit,
    onSystemSettings: () -> Unit,
    onInstallVoiceData: () -> Unit,
    onNeuralDownload: () -> Unit,
    onNeuralCancel: () -> Unit,
    onNeuralDelete: () -> Unit,
    onNeuralToggle: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var search by remember { mutableStateOf("") }
    var onlyTarget by remember { mutableStateOf(true) }
    val targetPrefix = state.target.substringBefore('-').lowercase()
    val neuralVoices = remember(state.neuralInstalled, state.target) {
        if (state.neuralInstalled) VoiceModels.voicesFor(state.target) else emptyList<NeuralVoice>()
    }
    val filtered = state.voices.filter { voice ->
        val matchesSearch = search.isBlank() ||
            voice.displayName.contains(search, ignoreCase = true) ||
            voice.name.contains(search, ignoreCase = true)
        val matchesTarget = !onlyTarget ||
            voice.localeTag.substringBefore('-').lowercase() == targetPrefix
        matchesSearch && matchesTarget
    }
    val neuralFiltered = neuralVoices.filter { voice ->
        search.isBlank() ||
            voice.id.contains(search, ignoreCase = true) ||
            voice.locale.contains(search, ignoreCase = true)
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = NeonPanel,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = NeonCyan)
                Text(
                    text = stringResource(R.string.settings_voice),
                    style = NeonMono.copy(
                        color = NeonCyan,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        letterSpacing = 1.sp,
                    ),
                )
            }

            Text(
                text = stringResource(R.string.voice_hint),
                style = NeonMono.copy(color = NeonDim, fontSize = 10.sp),
            )

            HorizontalDivider(color = NeonOutline.copy(alpha = 0.3f))
            NeuralVoicePanel(
                installed = state.neuralInstalled,
                enabled = state.neuralEnabled,
                download = state.neuralDownload,
                onDownload = onNeuralDownload,
                onCancel = onNeuralCancel,
                onDelete = onNeuralDelete,
                onToggle = onNeuralToggle,
            )
            if (state.neuralInstalled && neuralVoices.isEmpty()) {
                Text(
                    text = stringResource(R.string.voice_neural_unsupported),
                    style = NeonMono.copy(color = NeonDim, fontSize = 9.sp),
                )
            }
            OutlinedButton(
                onClick = onInstallVoiceData,
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, NeonOutline.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonDim),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Text(
                    text = stringResource(R.string.btn_install_voice_data),
                    style = NeonMono.copy(fontSize = 9.sp),
                )
            }
            HorizontalDivider(color = NeonOutline.copy(alpha = 0.3f))

            Text(
                text = stringResource(R.string.voice_rate, "%.2f".format(state.speechRate)),
                style = NeonMono.copy(color = NeonMagenta, fontSize = 11.sp),
            )
            Slider(
                value = state.speechRate,
                onValueChange = onRate,
                valueRange = 0.5f..2.0f,
                steps = 14,
            )

            Text(
                text = stringResource(R.string.voice_pitch, "%.2f".format(state.speechPitch)),
                style = NeonMono.copy(color = NeonMagenta, fontSize = 11.sp),
            )
            Slider(
                value = state.speechPitch,
                onValueChange = onPitch,
                valueRange = 0.5f..2.0f,
                steps = 14,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onTest,
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, NeonGreen),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonGreen),
                ) {
                    Text(
                        stringResource(R.string.btn_test_voice),
                        style = NeonMono.copy(fontSize = 10.sp),
                    )
                }
                OutlinedButton(
                    onClick = onSystemSettings,
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, NeonCyan),
                ) {
                    Text(
                        stringResource(R.string.btn_voice_system),
                        style = NeonMono.copy(fontSize = 10.sp),
                    )
                }
            }

            OutlinedButton(
                onClick = onKawaii,
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, NeonMagenta),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonMagenta),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.btn_kawaii_voice),
                    style = NeonMono.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(start = 6.dp),
                )
            }

            HorizontalDivider(color = NeonOutline.copy(alpha = 0.3f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = { onlyTarget = !onlyTarget },
                    border = BorderStroke(1.dp, if (onlyTarget) NeonCyan else NeonOutline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (onlyTarget) NeonCyan else NeonDim,
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Text(
                        stringResource(R.string.voice_only_target, Languages.label(state.target)),
                        style = NeonMono.copy(fontSize = 9.sp),
                    )
                }
                if (!state.voicesLoading) {
                    Text(
                        text = stringResource(R.string.fmt_voice_count, filtered.size),
                        style = NeonMono.copy(color = NeonDim, fontSize = 9.sp),
                    )
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        stringResource(R.string.voice_search),
                        style = NeonMono.copy(fontSize = 11.sp),
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = NeonDim,
                        modifier = Modifier.size(18.dp),
                    )
                },
                singleLine = true,
                textStyle = NeonMono.copy(color = NeonText, fontSize = 12.sp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = NeonOutline,
                    cursorColor = NeonCyan,
                ),
            )

            when {
                state.voicesLoading -> Text(
                    stringResource(R.string.voice_loading),
                    style = NeonMono.copy(color = NeonDim, fontSize = 11.sp),
                )

                else -> {
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        item(key = "__auto__") {
                            VoiceListRow(
                                title = stringResource(R.string.voice_auto),
                                subtitle = stringResource(R.string.voice_auto_desc),
                                badge = null,
                                selected = state.voiceName.isBlank(),
                                onClick = { onSelect("") },
                            )
                        }
                        if (neuralFiltered.isNotEmpty()) {
                            item(key = "__neural_header__") {
                                VoiceSectionHeader(stringResource(R.string.neural_voices_header))
                            }
                            items(items = neuralFiltered, key = { "neural:" + it.id }) { voice ->
                                VoiceListRow(
                                    title = voice.id,
                                    subtitle = "Kokoro · " + voice.locale,
                                    badge = stringResource(R.string.voice_neural_badge),
                                    selected = state.voiceName == VoiceModels.neuralVoiceKey(voice.id),
                                    onClick = { onSelect(VoiceModels.neuralVoiceKey(voice.id)) },
                                )
                            }
                        }
                        if (filtered.isNotEmpty()) {
                            item(key = "__system_header__") {
                                VoiceSectionHeader(stringResource(R.string.system_voices_header))
                            }
                            items(items = filtered, key = { "system:" + it.name }) { voice ->
                                VoiceListRow(
                                    title = voice.displayName,
                                    subtitle = voice.name,
                                    badge = voiceQualityLabel(voice.quality) +
                                        if (voice.requiresNetwork) {
                                            " · " + stringResource(R.string.voice_online_badge)
                                        } else {
                                            ""
                                        },
                                    selected = voice.name == state.voiceName,
                                    onClick = { onSelect(voice.name) },
                                )
                            }
                        }
                    }
                    if (filtered.isEmpty() && neuralFiltered.isEmpty()) {
                        Text(
                            text = stringResource(R.string.voice_none),
                            style = NeonMono.copy(color = NeonDanger, fontSize = 11.sp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showLanguage by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = NeonPanel,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Palette, contentDescription = null, tint = NeonCyan)
                Text(
                    text = stringResource(R.string.settings_title),
                    style = NeonMono.copy(
                        color = NeonCyan,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        letterSpacing = 1.sp,
                    ),
                )
            }

            Text(
                text = stringResource(R.string.settings_theme),
                style = NeonMono.copy(color = NeonMagenta, fontSize = 11.sp, letterSpacing = 1.sp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NeonColorTheme.entries.forEach { theme ->
                    ThemeChip(
                        theme = theme,
                        selected = theme.id == settings.themeId,
                        onClick = { onSettingsChange(settings.copy(themeId = theme.id)) },
                    )
                }
            }

            HorizontalDivider(color = NeonOutline.copy(alpha = 0.3f))

            Text(
                text = stringResource(R.string.settings_appearance),
                style = NeonMono.copy(color = NeonMagenta, fontSize = 11.sp, letterSpacing = 1.sp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NeonAppearance.entries.forEach { appearance ->
                    val active = appearance == settings.appearance
                    OutlinedButton(
                        onClick = { onSettingsChange(settings.copy(appearance = appearance)) },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, if (active) NeonCyan else NeonOutline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (active) NeonCyan else NeonDim,
                        ),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                    ) {
                        Text(stringResource(appearance.labelRes), style = NeonMono.copy(fontSize = 10.sp))
                    }
                }
            }

            HorizontalDivider(color = NeonOutline.copy(alpha = 0.3f))

            Text(
                text = stringResource(R.string.settings_language),
                style = NeonMono.copy(color = NeonMagenta, fontSize = 11.sp, letterSpacing = 1.sp),
            )
            val currentLangRes = AppLanguageOptions.firstOrNull { it.first == settings.language }?.second
                ?: R.string.lang_system
            OutlinedButton(
                onClick = { showLanguage = true },
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, NeonCyan),
            ) {
                Text(
                    text = stringResource(currentLangRes),
                    style = NeonMono.copy(color = NeonCyan, fontSize = 12.sp),
                    modifier = Modifier.weight(1f),
                )
                Text("▾", style = NeonMono.copy(color = NeonCyan, fontSize = 14.sp))
            }

            HorizontalDivider(color = NeonOutline.copy(alpha = 0.3f))

            Text(
                text = stringResource(R.string.settings_privacy),
                style = NeonMono.copy(color = NeonMagenta, fontSize = 11.sp, letterSpacing = 1.sp),
            )
            Text(
                text = stringResource(R.string.settings_privacy_desc),
                style = NeonMono.copy(color = NeonDim, fontSize = 10.sp),
            )
            Text(
                text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                style = NeonMono.copy(color = NeonDim, fontSize = 9.sp, letterSpacing = 1.sp),
            )
        }
    }

    if (showLanguage) {
        AlertDialog(
            onDismissRequest = { showLanguage = false },
            title = {
                Text(
                    stringResource(R.string.settings_language),
                    style = NeonMono.copy(color = NeonCyan, fontSize = 14.sp),
                )
            },
            confirmButton = {
                TextButton(onClick = { showLanguage = false }) {
                    Text(stringResource(R.string.btn_close), style = NeonMono.copy(color = NeonCyan))
                }
            },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(items = AppLanguageOptions, key = { it.first }) { (code, labelRes) ->
                        val active = code == settings.language
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSettingsChange(settings.copy(language = code))
                                    showLanguage = false
                                }
                                .background(if (active) NeonCyan.copy(alpha = 0.12f) else Color.Transparent)
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                style = NeonMono.copy(
                                    color = if (active) NeonCyan else NeonText,
                                    fontSize = 13.sp,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            if (active) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = NeonGreen,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            },
            containerColor = NeonPanel,
        )
    }
}

@Composable
private fun ThemeChip(theme: NeonColorTheme, selected: Boolean, onClick: () -> Unit) {
    val preview: NeonPalette = theme.dark
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(66.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .background(
                    Brush.linearGradient(listOf(preview.primary, preview.secondary, preview.tertiary)),
                    RoundedCornerShape(12.dp),
                )
                .then(
                    if (selected) {
                        Modifier.background(Color.Transparent)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .background(preview.background.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
            )
            if (selected) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Text(
            text = stringResource(theme.labelRes),
            style = NeonMono.copy(
                color = if (selected) NeonCyan else NeonDim,
                fontSize = 9.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelSheet(
    state: TranslateUiState,
    vm: TranslateViewModel,
    onDismiss: () -> Unit,
    onSystemSettings: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? -> uri?.let(vm::importModel) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = NeonPanel,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.sheet_models_title),
                style = NeonMono.copy(
                    color = NeonCyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    letterSpacing = 1.sp,
                ),
            )
            Text(
                text = stringResource(R.string.sheet_models_desc),
                style = NeonMono.copy(color = NeonDim, fontSize = 11.sp),
            )

            LazyColumn(
                modifier = Modifier.heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(items = state.models, key = { it.id }) { model ->
                    ModelRow(model = model, state = state, vm = vm)
                }
            }

            HorizontalDivider(color = NeonOutline.copy(alpha = 0.3f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f),
                    enabled = !state.importing,
                    border = BorderStroke(1.dp, NeonCyan),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                    Text(
                        text = " " + stringResource(
                            if (state.importing) R.string.btn_importing else R.string.btn_import,
                        ),
                        style = NeonMono.copy(fontSize = 10.sp, color = NeonCyan),
                    )
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    OutlinedButton(
                        onClick = onSystemSettings,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, NeonOutline),
                    ) {
                        Text(
                            stringResource(R.string.btn_system_models),
                            style = NeonMono.copy(fontSize = 10.sp, color = NeonDim),
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.sheet_models_footer1),
                style = NeonMono.copy(color = NeonDim, fontSize = 10.sp),
            )
            Text(
                text = stringResource(R.string.sheet_models_footer2),
                style = NeonMono.copy(color = NeonDim, fontSize = 10.sp),
            )
        }
    }
}

@Composable
private fun ModelRow(model: ModelUi, state: TranslateUiState, vm: TranslateViewModel) {
    val download = state.download?.takeIf { it.modelId == model.id }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = NeonBg),
        border = BorderStroke(
            1.dp,
            when {
                model.selected -> NeonGreen
                model.installed -> NeonCyan.copy(alpha = 0.6f)
                else -> NeonOutline.copy(alpha = 0.4f)
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = model.name,
                    style = NeonMono.copy(color = NeonText, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = model.badge,
                    style = NeonMono.copy(color = NeonBg, fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier
                        .background(if (model.selected) NeonGreen else NeonCyan, RoundedCornerShape(3.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Text(
                text = model.description,
                style = NeonMono.copy(color = NeonDim, fontSize = 10.sp),
            )
            Text(
                text = "${model.size} · " + stringResource(
                    if (model.installed) R.string.state_installed else R.string.state_not_downloaded,
                ),
                style = NeonMono.copy(color = if (model.installed) NeonGreen else NeonDim, fontSize = 10.sp),
            )

            if (download != null && download.error == null) {
                LinearProgressIndicator(
                    progress = { download.fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = NeonCyan,
                    trackColor = NeonDim.copy(alpha = 0.2f),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${LocalModels.humanSize(download.downloaded)} / ${LocalModels.humanSize(download.total)}",
                        style = NeonMono.copy(color = NeonCyan, fontSize = 10.sp),
                    )
                    TextButton(onClick = vm::cancelDownload) {
                        Text(
                            stringResource(R.string.btn_cancel),
                            style = NeonMono.copy(color = NeonDanger, fontSize = 10.sp),
                        )
                    }
                }
            } else if (download?.error != null) {
                Text(
                    text = stringResource(R.string.fmt_error, download.error),
                    style = NeonMono.copy(color = NeonDanger, fontSize = 10.sp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = vm::dismissDownloadError) {
                        Text(
                            stringResource(R.string.btn_close),
                            style = NeonMono.copy(color = NeonDim, fontSize = 10.sp),
                        )
                    }
                    TextButton(onClick = { vm.dismissDownloadError(); vm.downloadModel(model.id) }) {
                        Text(
                            stringResource(R.string.btn_retry),
                            style = NeonMono.copy(color = NeonCyan, fontSize = 10.sp),
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (model.installed) {
                        TextButton(onClick = { vm.deleteModel(model.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, tint = NeonDanger, modifier = Modifier.size(14.dp))
                            Text(
                                " " + stringResource(R.string.btn_delete),
                                style = NeonMono.copy(color = NeonDanger, fontSize = 10.sp),
                            )
                        }
                        if (model.selected) {
                            Text(
                                text = stringResource(R.string.state_in_use),
                                style = NeonMono.copy(color = NeonGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        } else {
                            Button(
                                onClick = { vm.selectModel(model.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = NeonBg),
                            ) {
                                Text(
                                    stringResource(R.string.btn_use),
                                    style = NeonMono.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    } else if (model.catalog) {
                        Button(
                            onClick = { vm.downloadModel(model.id) },
                            enabled = state.download == null,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = NeonBg),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text(
                                " " + stringResource(R.string.btn_download),
                                style = NeonMono.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySection(state: TranslateUiState, vm: TranslateViewModel) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.fmt_history, state.history.size),
            style = NeonMono.copy(
                color = NeonMagenta,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 1.sp,
            ),
        )
        TextButton(
            onClick = vm::clearHistory,
            enabled = state.history.isNotEmpty(),
        ) {
            Text(stringResource(R.string.btn_clear_all), style = NeonMono.copy(fontSize = 10.sp))
        }
    }

    if (state.history.isEmpty()) {
        Text(
            text = stringResource(R.string.history_empty),
            style = NeonMono.copy(color = NeonDim, fontSize = 11.sp),
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.history.take(12).forEach { item ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = NeonPanel),
                border = BorderStroke(1.dp, NeonOutline.copy(alpha = 0.4f)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${languageLabel(item.source)} → ${languageLabel(item.target)}",
                        style = NeonMono.copy(color = NeonMagenta, fontSize = 11.sp),
                    )
                    Text(
                        text = cut(item.input, 90),
                        style = NeonMono.copy(color = NeonDim, fontSize = 11.sp),
                    )
                    Text(
                        text = "→ ${cut(item.output, 90)}",
                        style = NeonMono.copy(color = NeonCyan, fontSize = 12.sp),
                    )
                    Text(
                        text = providerLabel(item.provider),
                        style = NeonMono.copy(color = providerColor(item.provider), fontSize = 10.sp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = {
                                vm.onInput(item.input)
                                vm.onSource(item.source)
                                vm.onTarget(item.target)
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = NeonCyan),
                        ) {
                            Text(stringResource(R.string.btn_reuse), style = NeonMono.copy(fontSize = 10.sp))
                        }
                        TextButton(
                            onClick = { vm.removeHistory(item.id) },
                            colors = ButtonDefaults.textButtonColors(contentColor = NeonDanger),
                        ) {
                            Text(stringResource(R.string.btn_remove), style = NeonMono.copy(fontSize = 10.sp))
                        }
                    }
                }
            }
        }
    }
}

private fun cut(value: String, max: Int): String =
    if (value.length <= max) value else value.take(max) + "…"
