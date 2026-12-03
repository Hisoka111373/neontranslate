package com.apkscode.neontranslate.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apkscode.neontranslate.ai.LocalModels
import com.apkscode.neontranslate.data.Language
import com.apkscode.neontranslate.data.Languages
import com.apkscode.neontranslate.data.TranslationEngine
import com.apkscode.neontranslate.data.TranslationMode
import com.apkscode.neontranslate.data.TranslationProvider

private val NeonBg = Color(0xFF04060D)
private val NeonPanel = Color(0xFF0A1020)
private val NeonCyan = Color(0xFF00F0FF)
private val NeonMagenta = Color(0xFFFF2BD6)
private val NeonGreen = Color(0xFF39FF14)
private val NeonDim = Color(0xFF7C93B4)
private val NeonDanger = Color(0xFFFF3B5C)
private val NeonMono = TextStyle(fontFamily = FontFamily.Monospace)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslateScreen(vm: TranslateViewModel) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    var showModels by remember { mutableStateOf(false) }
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

    Scaffold(
        containerColor = NeonBg,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "NEONTRANSLATE",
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
                            contentDescription = "Modelo de IA",
                            tint = if (state.hasLocalModel) NeonGreen else NeonCyan,
                        )
                    }
                    IconButton(onClick = { showModels = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Ajustes del modelo",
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
                text = "// TRADUCCIÓN MULTIMOTOR",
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
                    label = "ORIGEN",
                    selected = state.source,
                    options = listOf(Languages.AUTO) + Languages.ALL,
                    onSelect = vm::onSource,
                    modifier = Modifier.weight(1f),
                )
                LanguageSelector(
                    label = "DESTINO",
                    selected = state.target,
                    options = Languages.ALL,
                    onSelect = vm::onTarget,
                    modifier = Modifier.weight(1f),
                )
            }

            Text(
                text = "MODO",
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
                Text("INTERCAMBIAR", style = NeonMono.copy(fontWeight = FontWeight.Bold))
            }

            OutlinedTextField(
                value = state.input,
                onValueChange = vm::onInput,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                label = { Text("TEXTO DE ENTRADA") },
                placeholder = {
                    Text(
                        text = "Escribe o pega el texto aquí...",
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
                            contentDescription = "Dictar",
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
                            text = "DET: ${state.detectedPreview.ifBlank { "—" }}",
                            style = NeonMono.copy(color = NeonCyan, fontSize = 10.sp),
                        )
                        Text(
                            text = "${state.input.length} CARÁCTERES",
                            style = NeonMono.copy(color = NeonDim, fontSize = 10.sp),
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = NeonDim,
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
                    text = if (state.busy) "TRADUCIENDO..." else "TRADUCIR",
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
                    text = if (state.listening) "ESCUCHANDO..." else "HABLAR Y TRADUCIR",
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
                        text = if (state.speaking) "DETENER" else "ESCUCHAR",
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
                        text = "AUTO-VOZ: ${if (state.autoSpeak) "SÍ" else "NO"}",
                        style = NeonMono.copy(fontSize = 10.sp, color = NeonMagenta),
                    )
                }
            }

            state.voiceError?.let { message ->
                Text(
                    text = "VOZ: $message",
                    style = NeonMono.copy(color = NeonDanger, fontSize = 11.sp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = vm::clear,
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, NeonDim),
                ) {
                    Text("LIMPIAR", style = NeonMono.copy(fontSize = 10.sp))
                }
                OutlinedButton(
                    onClick = { vm.copy(context) },
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, NeonCyan),
                ) {
                    Text("COPIAR", style = NeonMono.copy(fontSize = 10.sp))
                }
                OutlinedButton(
                    onClick = { vm.share(context) },
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, NeonMagenta),
                ) {
                    Text("COMPARTIR", style = NeonMono.copy(fontSize = 10.sp))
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
                        text = "RESULTADO",
                        style = NeonMono.copy(
                            color = NeonMagenta,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            letterSpacing = 2.sp,
                        ),
                    )
                    if (state.output.isEmpty()) {
                        Text(
                            text = "// awaiting signal...",
                            style = NeonMono.copy(color = NeonDim, fontSize = 13.sp),
                        )
                    } else {
                        Text(
                            text = state.output,
                            style = NeonMono.copy(color = Color(0xFFE6F7FF), fontSize = 15.sp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        state.provider?.let { provider ->
                            Text(
                                text = provider.label,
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
                                text = "DET: ${state.detected}",
                                style = NeonMono.copy(color = NeonCyan, fontSize = 11.sp),
                            )
                        }
                        if (state.provider != null && state.confidence > 0f) {
                            Text(
                                text = "CONF: ${(state.confidence * 100).toInt()}%",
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
                        text = if (state.hasLocalModel) "IA LOCAL ACTIVA" else "IA LOCAL SIN MODELO",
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
                            "Descarga un modelo para traducir sin internet"
                        },
                        style = NeonMono.copy(color = NeonDim, fontSize = 10.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = onOpen) {
                    Text("GESTIONAR", style = NeonMono.copy(fontSize = 10.sp, color = NeonCyan))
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
                        text = "DESCARGANDO ${download.name.uppercase()} · " +
                            "${LocalModels.humanSize(download.downloaded)} / ${LocalModels.humanSize(download.total)}",
                        style = NeonMono.copy(color = NeonCyan, fontSize = 10.sp),
                    )
                } else {
                    Text(
                        text = "ERROR DE DESCARGA: ${download.error}",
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
                border = BorderStroke(1.dp, if (selected) NeonCyan else NeonDim),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (selected) NeonCyan else NeonDim,
                ),
            ) {
                Text(mode.label, style = NeonMono.copy(fontSize = 10.sp))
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
        border = BorderStroke(1.dp, NeonDim),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = label,
                style = NeonMono.copy(color = NeonDim, fontSize = 9.sp, letterSpacing = 1.sp),
            )
            Text(
                text = Languages.label(selected),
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
        title = { Text("ELEGIR $title", style = NeonMono.copy(color = NeonCyan, fontSize = 14.sp)) },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("CERRAR", style = NeonMono.copy(color = NeonCyan))
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Buscar idioma...", style = NeonMono.copy(color = NeonDim)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    textStyle = NeonMono,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = NeonDim,
                        cursorColor = NeonCyan,
                    ),
                )
                HorizontalDivider(color = NeonDim.copy(alpha = 0.3f))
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
                                text = language.name,
                                style = NeonMono.copy(
                                    color = if (active) NeonCyan else Color(0xFFE6F7FF),
                                    fontSize = 12.sp,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = if (language.code == "auto") "AUTO" else language.code.uppercase(),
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
                text = "MODELO DE IA LOCAL",
                style = NeonMono.copy(
                    color = NeonCyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    letterSpacing = 1.sp,
                ),
            )
            Text(
                text = "Se descarga una sola vez y luego traduce sin internet. " +
                    "Cuanto más grande, mejor calidad y más lento.",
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

            HorizontalDivider(color = NeonDim.copy(alpha = 0.3f))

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
                        text = if (state.importing) " IMPORTANDO..." else " IMPORTAR .LITERTLM",
                        style = NeonMono.copy(fontSize = 10.sp, color = NeonCyan),
                    )
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    OutlinedButton(
                        onClick = onSystemSettings,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, NeonDim),
                    ) {
                        Text("MODELOS DEL SISTEMA", style = NeonMono.copy(fontSize = 10.sp, color = NeonDim))
                    }
                }
            }

            Text(
                text = "La IA local funciona en cualquier Android 8+. ML Kit y el traductor " +
                    "del sistema se usan solos cuando el dispositivo los tiene. EN LÍNEA no " +
                    "necesita descargar nada.",
                style = NeonMono.copy(color = NeonDim, fontSize = 10.sp),
            )
            Text(
                text = "El dictado y la lectura en voz alta usan los servicios de voz del " +
                    "sistema: no agrandan el APK y dependen de las voces instaladas.",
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
                else -> NeonDim.copy(alpha = 0.4f)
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
                    style = NeonMono.copy(color = Color(0xFFE6F7FF), fontSize = 13.sp, fontWeight = FontWeight.Bold),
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
                text = "${model.size} · ${if (model.installed) "INSTALADO" else "NO DESCARGADO"}",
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
                        Text("CANCELAR", style = NeonMono.copy(color = NeonDanger, fontSize = 10.sp))
                    }
                }
            } else if (download?.error != null) {
                Text(
                    text = "ERROR: ${download.error}",
                    style = NeonMono.copy(color = NeonDanger, fontSize = 10.sp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = vm::dismissDownloadError) {
                        Text("CERRAR", style = NeonMono.copy(color = NeonDim, fontSize = 10.sp))
                    }
                    TextButton(onClick = { vm.dismissDownloadError(); vm.downloadModel(model.id) }) {
                        Text("REINTENTAR", style = NeonMono.copy(color = NeonCyan, fontSize = 10.sp))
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
                            Text(" BORRAR", style = NeonMono.copy(color = NeonDanger, fontSize = 10.sp))
                        }
                        if (model.selected) {
                            Text(
                                text = "EN USO",
                                style = NeonMono.copy(color = NeonGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        } else {
                            Button(
                                onClick = { vm.selectModel(model.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = NeonBg),
                            ) {
                                Text("USAR", style = NeonMono.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold))
                            }
                        }
                    } else if (model.catalog) {
                        Button(
                            onClick = { vm.downloadModel(model.id) },
                            enabled = state.download == null,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = NeonBg),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text(" DESCARGAR", style = NeonMono.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold))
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
            text = "HISTORIAL (${state.history.size}/12)",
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
            Text("BORRAR TODO", style = NeonMono.copy(fontSize = 10.sp))
        }
    }

    if (state.history.isEmpty()) {
        Text(
            text = "// sin señales guardadas",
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
                border = BorderStroke(1.dp, NeonDim.copy(alpha = 0.4f)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${Languages.label(item.source)} → ${Languages.label(item.target)}",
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
                        text = item.provider.label,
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
                            Text("REUTILIZAR", style = NeonMono.copy(fontSize = 10.sp))
                        }
                        TextButton(
                            onClick = { vm.removeHistory(item.id) },
                            colors = ButtonDefaults.textButtonColors(contentColor = NeonDanger),
                        ) {
                            Text("ELIMINAR", style = NeonMono.copy(fontSize = 10.sp))
                        }
                    }
                }
            }
        }
    }
}

private fun cut(value: String, max: Int): String =
    if (value.length <= max) value else value.take(max) + "…"
