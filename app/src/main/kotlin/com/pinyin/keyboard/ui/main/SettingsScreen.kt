package com.pinyin.keyboard.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pinyin.keyboard.settings.KeyboardLanguage
import com.pinyin.keyboard.settings.KeyboardSettings
import com.pinyin.keyboard.settings.KeyboardThemeMode
import com.pinyin.keyboard.settings.ToneInputMode
import com.pinyin.keyboard.ui.theme.TecladoPinyinTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: KeyboardSettings,
    isImeEnabled: Boolean,
    isImeSelected: Boolean,
    onOpenInputMethodSettings: () -> Unit,
    onShowInputMethodPicker: () -> Unit,
    onRefreshImeStatus: () -> Unit,
    onSelectToneMode: (ToneInputMode) -> Unit,
    onToggleHanzi: (Boolean) -> Unit,
    onToggleSpanishAutocorrect: (Boolean) -> Unit,
    onToggleNextWordPredictions: (Boolean) -> Unit,
    onToggleOnlineTranslator: (Boolean) -> Unit,
    onToggleSpacebarSwipe: (Boolean) -> Unit,
    onToggleNumberRow: (Boolean) -> Unit,
    onToggleHaptic: (Boolean) -> Unit,
    onSelectDefaultLanguage: (KeyboardLanguage) -> Unit,
    onSelectThemeMode: (KeyboardThemeMode) -> Unit,
) {
    var testText by rememberSaveable { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Teclado Pinyin",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Español · English · Pīnyīn · 汉字",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Setup & Activation Card
            SetupStatusCard(
                isImeEnabled = isImeEnabled,
                isImeSelected = isImeSelected,
                onOpenInputMethodSettings = onOpenInputMethodSettings,
                onShowInputMethodPicker = {
                    onShowInputMethodPicker()
                    onRefreshImeStatus()
                },
            )

            // 2. Interactive Test Box
            SectionHeader(
                icon = Icons.Rounded.Keyboard,
                title = "Probar teclado",
            )
            OutlinedTextField(
                value = testText,
                onValueChange = { testText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Zona de prueba") },
                placeholder = { Text("Escribe aquí: como estás, how are you, nǐ hǎo, 你好...") },
                minLines = 2,
                maxLines = 4,
                trailingIcon = {
                    if (testText.isNotEmpty()) {
                        IconButton(onClick = { testText = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Limpiar texto",
                            )
                        }
                    }
                },
            )

            // 3. Tone Input Mode Section
            SectionHeader(
                icon = Icons.Rounded.Tune,
                title = "Modo de tonos en Pinyin",
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ToneModeOptionCard(
                    title = "Pulsación larga",
                    badge = "Por defecto",
                    description = "Mantén pulsada una vocal (a, e, i, o, u, v) y desliza para elegir ā, á, ǎ, à o ü.",
                    selected = settings.toneInputMode == ToneInputMode.LONG_PRESS,
                    onClick = { onSelectToneMode(ToneInputMode.LONG_PRESS) },
                )
                ToneModeOptionCard(
                    title = "Números a tonos",
                    badge = "Rápido",
                    description = "Escribe el tono al final de la sílaba: ni3 → nǐ, hao3 → hǎo, lv4 → lǜ. Activa la fila numérica.",
                    selected = settings.toneInputMode == ToneInputMode.NUMBER_TO_TONE,
                    onClick = { onSelectToneMode(ToneInputMode.NUMBER_TO_TONE) },
                )
                ToneModeOptionCard(
                    title = "Barra superior de tonos",
                    badge = null,
                    description = "Muestra las 4 variantes tonales de la sílaba actual (nī, ní, nǐ, nì) y botones ˉ ˊ ˇ ˋ arriba del teclado.",
                    selected = settings.toneInputMode == ToneInputMode.TONE_BAR,
                    onClick = { onSelectToneMode(ToneInputMode.TONE_BAR) },
                )
                ToneModeOptionCard(
                    title = "Combinado (todos los modos)",
                    badge = null,
                    description = "Habilita pulsación larga, números a tonos y barra superior al mismo tiempo.",
                    selected = settings.toneInputMode == ToneInputMode.COMBINED,
                    onClick = { onSelectToneMode(ToneInputMode.COMBINED) },
                )
            }

            // 4. Chinese Conversion & Typing Preferences
            SectionHeader(
                icon = Icons.Rounded.Translate,
                title = "Idioma y conversión",
            )
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingSwitchRow(
                        title = "Conversión a caracteres chinos (汉字)",
                        subtitle = "Sugiere caracteres y palabras Hanzi mientras escribes Pinyin (diccionario completo sin conexión).",
                        checked = settings.hanziConversionEnabled,
                        onCheckedChange = onToggleHanzi,
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingSwitchRow(
                        title = "Autocorrector (Español e Inglés)",
                        subtitle = "Corrige automáticamente al pulsar espacio. La barra muestra 3 opciones: izquierda conserva tu palabra literal, centro muestra la corrección y derecha otra sugerencia.",
                        checked = settings.spanishAutocorrectEnabled,
                        onCheckedChange = onToggleSpanishAutocorrect,
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingSwitchRow(
                        title = "Sugerencias de siguiente palabra (ES / EN / 中文)",
                        subtitle = "Predice la siguiente palabra en la barra superior en Español (como → estás), Inglés (how → are) y Chino Pinyin / 汉字 (你 → 好 → 吗).",
                        checked = settings.nextWordPredictionsEnabled,
                        onCheckedChange = onToggleNextWordPredictions,
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingSwitchRow(
                        title = "Traductor online en el teclado (aあ · +100 idiomas)",
                        subtitle = "Muestra el botón aあ en la barra superior para traducir al instante entre más de 100 idiomas e insertar 汉字 o Pīnyīn con tonos. Solo usa internet cuando abres el traductor.",
                        checked = settings.onlineTranslatorEnabled,
                        onCheckedChange = onToggleOnlineTranslator,
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingSwitchRow(
                        title = "Deslizar barra espaciadora para cambiar idioma",
                        subtitle = "Desliza a la izquierda o derecha en el espacio para alternar entre Español, Inglés y Pinyin.",
                        checked = settings.spacebarSwipeToSwitch,
                        onCheckedChange = onToggleSpacebarSwipe,
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingSwitchRow(
                        title = "Mostrar fila de números (1–0)",
                        subtitle = "Mantiene visibles los números encima de la primera fila de letras.",
                        checked = settings.showNumberRow,
                        onCheckedChange = onToggleNumberRow,
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingSwitchRow(
                        title = "Vibración al pulsar",
                        subtitle = "Respuesta háptica suave al tocar teclas y cambiar de idioma.",
                        checked = settings.hapticFeedback,
                        onCheckedChange = onToggleHaptic,
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Idioma inicial del teclado",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            KeyboardLanguage.entries.forEachIndexed { index, lang ->
                                SegmentedButton(
                                    selected = settings.defaultLanguage == lang,
                                    onClick = { onSelectDefaultLanguage(lang) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = KeyboardLanguage.entries.size,
                                    ),
                                ) {
                                    Text(lang.displayLabel)
                                }
                            }
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Tema del teclado",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            KeyboardThemeMode.entries.forEachIndexed { index, mode ->
                                SegmentedButton(
                                    selected = settings.themeMode == mode,
                                    onClick = { onSelectThemeMode(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = KeyboardThemeMode.entries.size,
                                    ),
                                ) {
                                    Text(mode.displayLabel)
                                }
                            }
                        }
                    }
                }
            }

            // 5. Quick Gesture & Rules Guide
            QuickGuideCard()

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SetupStatusCard(
    isImeEnabled: Boolean,
    isImeSelected: Boolean,
    onOpenInputMethodSettings: () -> Unit,
    onShowInputMethodPicker: () -> Unit,
) {
    val allReady = isImeEnabled && isImeSelected
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (allReady) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
        ),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = if (allReady) Icons.Rounded.CheckCircle else Icons.Rounded.Settings,
                    contentDescription = null,
                    tint = if (allReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column {
                    Text(
                        text = if (allReady) "Teclado listo para usar" else "Configuración inicial",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = when {
                            allReady -> "Teclado Pinyin está habilitado y activo en el sistema."
                            isImeEnabled -> "Paso 2: selecciona Teclado Pinyin como tu teclado actual."
                            else -> "Paso 1: habilita Teclado Pinyin en los ajustes de Android."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!isImeEnabled) {
                    Button(
                        onClick = onOpenInputMethodSettings,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text("1. Activar teclado")
                    }
                } else {
                    FilledTonalButton(
                        onClick = onOpenInputMethodSettings,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text("Ajustes Android")
                    }
                }

                if (isImeEnabled && !isImeSelected) {
                    Button(
                        onClick = onShowInputMethodPicker,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text("2. Elegir teclado")
                    }
                } else {
                    FilledTonalButton(
                        onClick = onShowInputMethodPicker,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text("Cambiar teclado")
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    icon: ImageVector,
    title: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ToneModeOptionCard(
    title: String,
    badge: String?,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.18f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (badge != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun QuickGuideCard() {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Swipe,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Atajos y gestos rápidos",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            GuideBullet("Desliza izquierda o derecha en la barra espaciadora para alternar Español ⇄ Pinyin.")
            GuideBullet("Toca el botón 🌐 ES / PY para cambiar de idioma con un toque (mantenlo pulsado para elegir otro teclado de Android).")
            GuideBullet("En Pinyin, toca el botón «Pīnyīn / 汉字» en la barra superior para activar o desactivar caracteres chinos al instante.")
            GuideBullet("En modo 汉字, pulsa Espacio para elegir el primer carácter sugerido o Intro para insertar el Pinyin.")
            GuideBullet("Toca «aあ» en la barra superior para traducir en vivo entre +100 idiomas (al traducir a chino puedes insertar 汉字 o Pīnyīn con tonos).")
            GuideBullet("Para escribir «ü» con números a tonos, usa la tecla «v» (ej.: nv3 → nǚ, lv4 → lǜ).")
        }
    }
}

@Composable
private fun GuideBullet(text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = Color(0xFF5A7385),
            modifier = Modifier
                .padding(top = 2.dp)
                .size(14.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    TecladoPinyinTheme {
        SettingsScreen(
            settings = KeyboardSettings(),
            isImeEnabled = true,
            isImeSelected = false,
            onOpenInputMethodSettings = {},
            onShowInputMethodPicker = {},
            onRefreshImeStatus = {},
            onSelectToneMode = {},
            onToggleHanzi = {},
            onToggleSpanishAutocorrect = {},
            onToggleNextWordPredictions = {},
            onToggleOnlineTranslator = {},
            onToggleSpacebarSwipe = {},
            onToggleNumberRow = {},
            onToggleHaptic = {},
            onSelectDefaultLanguage = {},
            onSelectThemeMode = {},
        )
    }
}
