package com.apkscode.neontranslate.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apkscode.neontranslate.data.Language
import com.apkscode.neontranslate.data.Languages
import com.apkscode.neontranslate.data.TranslationEngine
import com.apkscode.neontranslate.data.TranslationMode

private val NeonBg = Color(0xFF04060D)
private val NeonPanel = Color(0xFF0A1020)
private val NeonCyan = Color(0xFF00F0FF)
private val NeonMagenta = Color(0xFFFF2BD6)
private val NeonDim = Color(0xFF7C93B4)
private val NeonDanger = Color(0xFFFF3B5C)
private val NeonMono = TextStyle(fontFamily = FontFamily.Monospace)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslateScreen(vm: TranslateViewModel) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current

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
                    IconButton(
                        onClick = {
                            val intent = TranslationEngine.modelSettingsIntent(context)
                            if (intent != null) {
                                runCatching {
                                    context.startIntentSender(intent.intentSender, null, 0, 0, 0)
                                }
                            }
                        },
                    ) {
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TranslationMode.entries.forEach { mode ->
                    val selected = state.mode == mode
                    OutlinedButton(
                        onClick = { vm.onMode(mode) },
                        modifier = Modifier.weight(1f),
                        enabled = !state.busy,
                        border = BorderStroke(1.dp, if (selected) NeonCyan else NeonDim),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (selected) NeonCyan else NeonDim,
                        ),
                    ) {
                        Text(mode.label, style = NeonMono.copy(fontSize = 10.sp))
                    }
                }
            }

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
                                    .background(NeonMagenta, RoundedCornerShape(4.dp))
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageSelector(
    label: String,
    selected: String,
    options: List<Language>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = Languages.label(selected),
            onValueChange = {},
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            textStyle = NeonMono.copy(fontSize = 11.sp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = NeonCyan,
                unfocusedBorderColor = NeonDim,
                focusedLabelColor = NeonCyan,
            ),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { language ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "${language.code.uppercase()} • ${language.name}",
                            style = NeonMono.copy(fontSize = 11.sp),
                        )
                    },
                    onClick = {
                        onSelect(language.code)
                        expanded = false
                    },
                )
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
                        style = NeonMono.copy(color = NeonDim, fontSize = 10.sp),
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
