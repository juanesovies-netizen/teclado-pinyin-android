package com.pinyin.keyboard.ime

import android.view.HapticFeedbackConstants
import android.view.inputmethod.EditorInfo
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.KeyboardCapslock
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pinyin.keyboard.engine.HanziCandidate
import com.pinyin.keyboard.engine.PinyinToneEngine
import com.pinyin.keyboard.settings.KeyboardLanguage
import com.pinyin.keyboard.settings.KeyboardSettings
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private data class KeyboardPalette(
    val background: Color,
    val toolbarBackground: Color,
    val keyBackground: Color,
    val keyPressed: Color,
    val specialKeyBackground: Color,
    val specialKeyPressed: Color,
    val actionKeyBackground: Color,
    val actionKeyContent: Color,
    val keyText: Color,
    val hintText: Color,
    val chipBackground: Color,
    val chipActiveBackground: Color,
    val chipActiveText: Color,
    val popupBackground: Color,
    val popupHighlight: Color,
    val popupHighlightText: Color,
    val divider: Color,
)

private val LightKeyboardPalette = KeyboardPalette(
    background = Color(0xFFE7ECF2),
    toolbarBackground = Color(0xFFF3F6FA),
    keyBackground = Color(0xFFFFFFFF),
    keyPressed = Color(0xFFD5E3F0),
    specialKeyBackground = Color(0xFFD3DCE6),
    specialKeyPressed = Color(0xFFBAC8D6),
    actionKeyBackground = Color(0xFF005B7F),
    actionKeyContent = Color(0xFFFFFFFF),
    keyText = Color(0xFF171C22),
    hintText = Color(0xFF6A7785),
    chipBackground = Color(0xFFE1E9F1),
    chipActiveBackground = Color(0xFF005B7F),
    chipActiveText = Color(0xFFFFFFFF),
    popupBackground = Color(0xFFFFFFFF),
    popupHighlight = Color(0xFF005B7F),
    popupHighlightText = Color(0xFFFFFFFF),
    divider = Color(0xFFD0D9E3),
)

private val DarkKeyboardPalette = KeyboardPalette(
    background = Color(0xFF15191E),
    toolbarBackground = Color(0xFF1C2128),
    keyBackground = Color(0xFF2B313A),
    keyPressed = Color(0xFF3E4856),
    specialKeyBackground = Color(0xFF212730),
    specialKeyPressed = Color(0xFF343D4A),
    actionKeyBackground = Color(0xFF53A8D8),
    actionKeyContent = Color(0xFF08202E),
    keyText = Color(0xFFF0F4F8),
    hintText = Color(0xFF8F9CA9),
    chipBackground = Color(0xFF2A323C),
    chipActiveBackground = Color(0xFF53A8D8),
    chipActiveText = Color(0xFF08202E),
    popupBackground = Color(0xFF2F3742),
    popupHighlight = Color(0xFF53A8D8),
    popupHighlightText = Color(0xFF08202E),
    divider = Color(0xFF2C343F),
)

private data class AccentPopupState(
    val keyRect: Rect,
    val variants: List<String>,
    val selectedIndex: Int,
    val popupLeftPx: Float,
    val popupTopPx: Float,
    val cellWidthPx: Float,
    val popupPaddingPx: Float,
)

private val NUMBER_ROW = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
private val QWERTY_ROW_1 = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
private val SPANISH_ROW_2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ñ")
private val PINYIN_ROW_2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
private val QWERTY_ROW_3 = listOf("z", "x", "c", "v", "b", "n", "m")

private val SYMBOLS_PAGE_1_ROW_1 = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
private val SYMBOLS_PAGE_1_ROW_2 = listOf("@", "#", "$", "%", "&", "-", "+", "(", ")", "/")
private val SYMBOLS_PAGE_1_ROW_3 = listOf("*", "\"", "'", ":", ";", "¡", "!", "¿", "?")

private val SYMBOLS_PAGE_2_ROW_1 = listOf("~", "`", "|", "•", "√", "π", "÷", "×", "{", "}")
private val SYMBOLS_PAGE_2_ROW_2 = listOf("£", "€", "¥", "¢", "^", "°", "=", "[", "]", "\\")
private val SYMBOLS_PAGE_2_ROW_3 = listOf("，", "。", "、", "？", "！", "「", "」", "<", ">")

@Composable
fun PinyinKeyboardScreen(
    uiState: KeyboardUiState,
    settings: KeyboardSettings,
    onKeyInput: (String) -> Unit,
    onBackspace: () -> Unit,
    onSpace: () -> Unit,
    onEnter: () -> Unit,
    onShiftTap: () -> Unit,
    onToggleSymbols: () -> Unit,
    onToggleSymbolPage: () -> Unit,
    onSwitchLanguage: () -> Unit,
    onShowSystemImePicker: () -> Unit,
    onToggleHanzi: () -> Unit,
    onToneMarkTap: (Int) -> Unit,
    onToneVariantSelected: (String) -> Unit,
    onUmlautTap: () -> Unit,
    onHanziSelected: (HanziCandidate) -> Unit,
    onSpanishSuggestionSelected: (WordSuggestionChip) -> Unit,
    onChineseNextWordSelected: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val palette = if (isSystemInDarkTheme()) DarkKeyboardPalette else LightKeyboardPalette
    val view = LocalView.current
    val density = LocalDensity.current

    var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var rootWidthPx by remember { mutableIntStateOf(0) }
    var popupState by remember { mutableStateOf<AccentPopupState?>(null) }

    fun performKeyHaptic(isLongPress: Boolean = false) {
        if (!settings.hapticFeedback) return
        val constant = if (isLongPress) {
            HapticFeedbackConstants.LONG_PRESS
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        }
        view.performHapticFeedback(constant)
    }

    fun showAccentPopup(keyRect: Rect, variants: List<String>) {
        if (variants.isEmpty() || rootWidthPx <= 0) return
        performKeyHaptic(isLongPress = true)
        val marginPx = with(density) { 6.dp.toPx() }
        val paddingPx = with(density) { 4.dp.toPx() }
        val maxCellPx = with(density) { 44.dp.toPx() }
        val availableWidth = (rootWidthPx - marginPx * 2 - paddingPx * 2).coerceAtLeast(100f)
        val cellWidthPx = minOf(maxCellPx, availableWidth / variants.size)
        val popupWidthPx = cellWidthPx * variants.size + paddingPx * 2
        val popupHeightPx = with(density) { 50.dp.toPx() }

        val desiredLeft = keyRect.center.x - popupWidthPx / 2f
        val clampedLeft = desiredLeft.coerceIn(marginPx, (rootWidthPx - popupWidthPx - marginPx).coerceAtLeast(marginPx))
        val top = (keyRect.top - popupHeightPx - with(density) { 6.dp.toPx() }).coerceAtLeast(marginPx)

        popupState = AccentPopupState(
            keyRect = keyRect,
            variants = variants,
            selectedIndex = 0,
            popupLeftPx = clampedLeft,
            popupTopPx = top,
            cellWidthPx = cellWidthPx,
            popupPaddingPx = paddingPx,
        )
    }

    fun updateAccentPopupSelection(pointerRootX: Float) {
        val current = popupState ?: return
        val relX = pointerRootX - (current.popupLeftPx + current.popupPaddingPx)
        val idx = (relX / current.cellWidthPx).toInt().coerceIn(0, current.variants.lastIndex)
        if (idx != current.selectedIndex) {
            performKeyHaptic(isLongPress = false)
            popupState = current.copy(selectedIndex = idx)
        }
    }

    fun dismissAccentPopup(commit: Boolean) {
        val current = popupState ?: return
        popupState = null
        if (commit) {
            current.variants.getOrNull(current.selectedIndex)?.let { chosen ->
                performKeyHaptic(isLongPress = false)
                onKeyInput(chosen)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.background)
            .navigationBarsPadding()
            .onGloballyPositioned { coords ->
                rootCoords = coords
                rootWidthPx = coords.size.width
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
        ) {
            // Top Smart Bar: Hanzi candidates / Pinyin Tone Bar / Quick mode & settings
            KeyboardToolbar(
                uiState = uiState,
                settings = settings,
                palette = palette,
                onHanziSelected = {
                    performKeyHaptic()
                    onHanziSelected(it)
                },
                onSpanishSuggestionSelected = {
                    performKeyHaptic()
                    onSpanishSuggestionSelected(it)
                },
                onChineseNextWordSelected = {
                    performKeyHaptic()
                    onChineseNextWordSelected(it)
                },
                onToneMarkTap = {
                    performKeyHaptic()
                    onToneMarkTap(it)
                },
                onToneVariantSelected = {
                    performKeyHaptic()
                    onToneVariantSelected(it)
                },
                onUmlautTap = {
                    performKeyHaptic()
                    onUmlautTap()
                },
                onToggleHanzi = {
                    performKeyHaptic()
                    onToggleHanzi()
                },
                onOpenSettings = {
                    performKeyHaptic()
                    onOpenSettings()
                },
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Optional Number Row (also shown automatically when Number-to-Tone mode is active)
            val showNumbers = !uiState.isSymbolMode && (
                settings.showNumberRow ||
                    (uiState.language == KeyboardLanguage.PINYIN && settings.toneInputMode.supportsNumberToTone)
                )
            if (showNumbers) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    NUMBER_ROW.forEach { digit ->
                        val isToneKey = uiState.language == KeyboardLanguage.PINYIN &&
                            settings.toneInputMode.supportsNumberToTone &&
                            digit in listOf("1", "2", "3", "4")
                        val hint = when {
                            !isToneKey -> null
                            digit == "1" -> "ˉ"
                            digit == "2" -> "ˊ"
                            digit == "3" -> "ˇ"
                            digit == "4" -> "ˋ"
                            else -> null
                        }
                        CharacterKey(
                            label = digit,
                            hint = hint,
                            variants = emptyList(),
                            palette = palette,
                            rootCoords = rootCoords,
                            compact = true,
                            onTap = {
                                performKeyHaptic()
                                onKeyInput(digit)
                            },
                            onShowPopup = ::showAccentPopup,
                            onUpdatePopup = ::updateAccentPopupSelection,
                            onDismissPopup = ::dismissAccentPopup,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
            }

            if (uiState.isSymbolMode) {
                SymbolsKeyboardBody(
                    symbolPage = uiState.symbolPage,
                    palette = palette,
                    rootCoords = rootCoords,
                    onKeyInput = {
                        performKeyHaptic()
                        onKeyInput(it)
                    },
                    onBackspace = {
                        performKeyHaptic()
                        onBackspace()
                    },
                    onToggleSymbolPage = {
                        performKeyHaptic()
                        onToggleSymbolPage()
                    },
                    onShowPopup = ::showAccentPopup,
                    onUpdatePopup = ::updateAccentPopupSelection,
                    onDismissPopup = ::dismissAccentPopup,
                )
            } else {
                AlphaKeyboardBody(
                    uiState = uiState,
                    settings = settings,
                    palette = palette,
                    rootCoords = rootCoords,
                    onKeyInput = {
                        performKeyHaptic()
                        onKeyInput(it)
                    },
                    onShiftTap = {
                        performKeyHaptic()
                        onShiftTap()
                    },
                    onBackspace = {
                        performKeyHaptic()
                        onBackspace()
                    },
                    onShowPopup = ::showAccentPopup,
                    onUpdatePopup = ::updateAccentPopupSelection,
                    onDismissPopup = ::dismissAccentPopup,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Bottom Control Row: ?123 | Language Globe | Spacebar (Swipeable) | , . | Enter
            BottomRow(
                uiState = uiState,
                settings = settings,
                palette = palette,
                rootCoords = rootCoords,
                onToggleSymbols = {
                    performKeyHaptic()
                    onToggleSymbols()
                },
                onSwitchLanguage = {
                    performKeyHaptic(isLongPress = true)
                    onSwitchLanguage()
                },
                onShowSystemImePicker = {
                    performKeyHaptic(isLongPress = true)
                    onShowSystemImePicker()
                },
                onSpace = {
                    performKeyHaptic()
                    onSpace()
                },
                onKeyInput = {
                    performKeyHaptic()
                    onKeyInput(it)
                },
                onEnter = {
                    performKeyHaptic()
                    onEnter()
                },
                onShowPopup = ::showAccentPopup,
                onUpdatePopup = ::updateAccentPopupSelection,
                onDismissPopup = ::dismissAccentPopup,
            )
        }

        // Floating Long-Press Accent / Tone Popup Overlay
        popupState?.let { popup ->
            AccentPopupOverlay(
                popup = popup,
                palette = palette,
            )
        }
    }
}

@Composable
private fun KeyboardToolbar(
    uiState: KeyboardUiState,
    settings: KeyboardSettings,
    palette: KeyboardPalette,
    onHanziSelected: (HanziCandidate) -> Unit,
    onSpanishSuggestionSelected: (WordSuggestionChip) -> Unit,
    onChineseNextWordSelected: (String) -> Unit,
    onToneMarkTap: (Int) -> Unit,
    onToneVariantSelected: (String) -> Unit,
    onUmlautTap: () -> Unit,
    onToggleHanzi: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(palette.toolbarBackground)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Center/Left scrollable area
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            when {
                // 1. Active Hanzi composition candidates
                uiState.language == KeyboardLanguage.PINYIN &&
                    settings.hanziConversionEnabled &&
                    uiState.hanziComposing.isNotEmpty() -> {
                    // Composing badge
                    Text(
                        text = uiState.hanziComposingDisplay,
                        color = palette.hintText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    if (uiState.hanziCandidates.isEmpty()) {
                        Text(
                            text = "Sin coincidencias",
                            color = palette.hintText,
                            fontSize = 13.sp,
                        )
                    } else {
                        uiState.hanziCandidates.forEachIndexed { index, candidate ->
                            ToolbarChip(
                                text = candidate.hanzi,
                                highlighted = index == 0,
                                palette = palette,
                                fontSizeSp = 18,
                                onClick = { onHanziSelected(candidate) },
                            )
                        }
                    }
                }

                // 2. Pinyin Tone Bar mode (when actively typing a syllable in Tone Bar / Combined mode)
                uiState.language == KeyboardLanguage.PINYIN &&
                    settings.toneInputMode.supportsToneBar &&
                    uiState.toneVariants.isNotEmpty() -> {
                    uiState.toneVariants.forEach { variant ->
                        ToolbarChip(
                            text = variant,
                            highlighted = false,
                            palette = palette,
                            fontSizeSp = 16,
                            onClick = { onToneVariantSelected(variant) },
                        )
                    }
                    if (uiState.trailingSyllable.contains('u', ignoreCase = true) ||
                        uiState.trailingSyllable.contains('v', ignoreCase = true)
                    ) {
                        ToolbarChip(
                            text = "ü",
                            highlighted = false,
                            palette = palette,
                            fontSizeSp = 15,
                            onClick = onUmlautTap,
                        )
                    }
                }

                // 3. Chinese next-word suggestions (works in BOTH Hanzi 汉字 and Pinyin with tones!)
                uiState.language == KeyboardLanguage.PINYIN &&
                    settings.nextWordPredictionsEnabled &&
                    uiState.chineseNextSuggestions.isNotEmpty() -> {
                    val chipFontSize = if (settings.hanziConversionEnabled) 17 else 14
                    uiState.chineseNextSuggestions.forEach { suggestion ->
                        ToolbarChip(
                            text = suggestion,
                            highlighted = false,
                            palette = palette,
                            fontSizeSp = chipFontSize,
                            onClick = { onChineseNextWordSelected(suggestion) },
                        )
                    }
                }

                // 4. Pinyin Tone Bar idle tone marks when no next-word predictions apply
                uiState.language == KeyboardLanguage.PINYIN && settings.toneInputMode.supportsToneBar -> {
                    listOf("ˉ" to 1, "ˊ" to 2, "ˇ" to 3, "ˋ" to 4).forEach { (mark, tone) ->
                        ToolbarChip(
                            text = "$tone $mark",
                            highlighted = false,
                            palette = palette,
                            fontSizeSp = 14,
                            onClick = { onToneMarkTap(tone) },
                        )
                    }
                    ToolbarChip(
                        text = "ü",
                        highlighted = false,
                        palette = palette,
                        fontSizeSp = 15,
                        onClick = onUmlautTap,
                    )
                }

                // 5. Informational status hint in Pinyin mode
                uiState.language == KeyboardLanguage.PINYIN -> {
                    val hintText = when {
                        settings.hanziConversionEnabled -> "Escribe Pinyin → 汉字"
                        settings.toneInputMode.supportsNumberToTone -> "Ej: ni3 → nǐ · lv4 → lǜ"
                        else -> "Mantén pulsada una vocal (a e i o u v)"
                    }
                    Text(
                        text = hintText,
                        color = palette.hintText,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }

                // 6. Spanish autocorrect & next-word suggestion chips
                uiState.language == KeyboardLanguage.SPANISH &&
                    uiState.spanishSuggestions.isNotEmpty() -> {
                    uiState.spanishSuggestions.forEach { chip ->
                        ToolbarChip(
                            text = chip.text,
                            highlighted = chip.isAutocorrect,
                            palette = palette,
                            fontSizeSp = 14,
                            onClick = { onSpanishSuggestionSelected(chip) },
                        )
                    }
                }

                else -> {
                    Text(
                        text = if (settings.spanishAutocorrectEnabled) {
                            "Español · Autocorrector activo"
                        } else {
                            "Español · Desliza espacio ⇄ Pinyin"
                        },
                        color = palette.hintText,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        // Right quick controls: Pinyin/Hanzi toggle pill (when in Pinyin) + Settings gear
        if (uiState.language == KeyboardLanguage.PINYIN) {
            ToolbarChip(
                text = if (settings.hanziConversionEnabled) "汉字" else "Pīnyīn",
                highlighted = settings.hanziConversionEnabled,
                palette = palette,
                fontSizeSp = 13,
                onClick = onToggleHanzi,
            )
            Spacer(modifier = Modifier.width(4.dp))
        }

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onOpenSettings),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Ajustes",
                tint = palette.hintText,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ToolbarChip(
    text: String,
    highlighted: Boolean,
    palette: KeyboardPalette,
    fontSizeSp: Int,
    onClick: () -> Unit,
) {
    val bg = if (highlighted) palette.chipActiveBackground else palette.chipBackground
    val fg = if (highlighted) palette.chipActiveText else palette.keyText
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = fontSizeSp.sp,
            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun AlphaKeyboardBody(
    uiState: KeyboardUiState,
    settings: KeyboardSettings,
    palette: KeyboardPalette,
    rootCoords: LayoutCoordinates?,
    onKeyInput: (String) -> Unit,
    onShiftTap: () -> Unit,
    onBackspace: () -> Unit,
    onShowPopup: (Rect, List<String>) -> Unit,
    onUpdatePopup: (Float) -> Unit,
    onDismissPopup: (Boolean) -> Unit,
) {
    val uppercase = uiState.isUppercase
    val isPinyin = uiState.language == KeyboardLanguage.PINYIN
    val allowLongPress = if (isPinyin) settings.toneInputMode.supportsLongPress else true

    fun variantsFor(baseKey: String): List<String> {
        if (!allowLongPress) return emptyList()
        return if (isPinyin) {
            PinyinToneEngine.pinyinLongPressVariants(baseKey, uppercase)
        } else {
            PinyinToneEngine.spanishLongPressVariants(baseKey, uppercase)
        }
    }

    fun hintFor(baseKey: String): String? {
        if (!allowLongPress) return null
        return if (isPinyin) {
            when (baseKey) {
                "a" -> "ā"
                "e" -> "ē"
                "i" -> "ī"
                "o" -> "ō"
                "u" -> "ū"
                "v" -> "ü"
                else -> null
            }
        } else {
            when (baseKey) {
                "a" -> "á"
                "e" -> "é"
                "i" -> "í"
                "o" -> "ó"
                "u" -> "ú"
                else -> null
            }
        }
    }

    // Row 1: Q W E R T Y U I O P
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        QWERTY_ROW_1.forEach { baseKey ->
            val display = if (uppercase) baseKey.uppercase() else baseKey
            CharacterKey(
                label = display,
                hint = hintFor(baseKey),
                variants = variantsFor(baseKey),
                palette = palette,
                rootCoords = rootCoords,
                onTap = { onKeyInput(display) },
                onShowPopup = onShowPopup,
                onUpdatePopup = onUpdatePopup,
                onDismissPopup = onDismissPopup,
            )
        }
    }

    Spacer(modifier = Modifier.height(6.dp))

    // Row 2: A S D F G H J K L [Ñ]
    val row2Keys = if (isPinyin) PINYIN_ROW_2 else SPANISH_ROW_2
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = if (isPinyin) 18.dp else 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        row2Keys.forEach { baseKey ->
            val display = if (uppercase) baseKey.uppercase() else baseKey
            CharacterKey(
                label = display,
                hint = hintFor(baseKey),
                variants = variantsFor(baseKey),
                palette = palette,
                rootCoords = rootCoords,
                onTap = { onKeyInput(display) },
                onShowPopup = onShowPopup,
                onUpdatePopup = onUpdatePopup,
                onDismissPopup = onDismissPopup,
            )
        }
    }

    Spacer(modifier = Modifier.height(6.dp))

    // Row 3: Shift | Z X C V B N M | Backspace
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ShiftKey(
            shiftState = uiState.shiftState,
            palette = palette,
            onClick = onShiftTap,
        )
        QWERTY_ROW_3.forEach { baseKey ->
            val display = if (uppercase) baseKey.uppercase() else baseKey
            CharacterKey(
                label = display,
                hint = hintFor(baseKey),
                variants = variantsFor(baseKey),
                palette = palette,
                rootCoords = rootCoords,
                onTap = { onKeyInput(display) },
                onShowPopup = onShowPopup,
                onUpdatePopup = onUpdatePopup,
                onDismissPopup = onDismissPopup,
            )
        }
        BackspaceKey(
            palette = palette,
            onBackspace = onBackspace,
        )
    }
}

@Composable
private fun SymbolsKeyboardBody(
    symbolPage: Int,
    palette: KeyboardPalette,
    rootCoords: LayoutCoordinates?,
    onKeyInput: (String) -> Unit,
    onBackspace: () -> Unit,
    onToggleSymbolPage: () -> Unit,
    onShowPopup: (Rect, List<String>) -> Unit,
    onUpdatePopup: (Float) -> Unit,
    onDismissPopup: (Boolean) -> Unit,
) {
    val row1 = if (symbolPage == 0) SYMBOLS_PAGE_1_ROW_1 else SYMBOLS_PAGE_2_ROW_1
    val row2 = if (symbolPage == 0) SYMBOLS_PAGE_1_ROW_2 else SYMBOLS_PAGE_2_ROW_2
    val row3 = if (symbolPage == 0) SYMBOLS_PAGE_1_ROW_3 else SYMBOLS_PAGE_2_ROW_3

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        row1.forEach { sym ->
            CharacterKey(
                label = sym,
                hint = null,
                variants = emptyList(),
                palette = palette,
                rootCoords = rootCoords,
                onTap = { onKeyInput(sym) },
                onShowPopup = onShowPopup,
                onUpdatePopup = onUpdatePopup,
                onDismissPopup = onDismissPopup,
            )
        }
    }

    Spacer(modifier = Modifier.height(6.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        row2.forEach { sym ->
            CharacterKey(
                label = sym,
                hint = null,
                variants = emptyList(),
                palette = palette,
                rootCoords = rootCoords,
                onTap = { onKeyInput(sym) },
                onShowPopup = onShowPopup,
                onUpdatePopup = onUpdatePopup,
                onDismissPopup = onDismissPopup,
            )
        }
    }

    Spacer(modifier = Modifier.height(6.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SpecialTextKey(
            label = if (symbolPage == 0) "=\\<" else "123",
            weight = 1.4f,
            palette = palette,
            onClick = onToggleSymbolPage,
        )
        row3.forEach { sym ->
            CharacterKey(
                label = sym,
                hint = null,
                variants = emptyList(),
                palette = palette,
                rootCoords = rootCoords,
                onTap = { onKeyInput(sym) },
                onShowPopup = onShowPopup,
                onUpdatePopup = onUpdatePopup,
                onDismissPopup = onDismissPopup,
            )
        }
        BackspaceKey(
            palette = palette,
            onBackspace = onBackspace,
        )
    }
}

@Composable
private fun BottomRow(
    uiState: KeyboardUiState,
    settings: KeyboardSettings,
    palette: KeyboardPalette,
    rootCoords: LayoutCoordinates?,
    onToggleSymbols: () -> Unit,
    onSwitchLanguage: () -> Unit,
    onShowSystemImePicker: () -> Unit,
    onSpace: () -> Unit,
    onKeyInput: (String) -> Unit,
    onEnter: () -> Unit,
    onShowPopup: (Rect, List<String>) -> Unit,
    onUpdatePopup: (Float) -> Unit,
    onDismissPopup: (Boolean) -> Unit,
) {
    val isChinesePunct = uiState.language == KeyboardLanguage.PINYIN && settings.hanziConversionEnabled
    val comma = if (isChinesePunct) "，" else ","
    val period = if (isChinesePunct) "。" else "."
    val periodVariants = if (isChinesePunct) {
        listOf("。", "？", "！", "、", "…", ".")
    } else {
        listOf(".", "?", "!", "¿", "¡", "…")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // ?123 / ABC toggle
        SpecialTextKey(
            label = if (uiState.isSymbolMode) "ABC" else "?123",
            weight = 1.35f,
            palette = palette,
            onClick = onToggleSymbols,
        )

        // Language switch key (tap = ES ⇄ Pinyin, long-press = Android IME picker)
        LanguageSwitchKey(
            language = uiState.language,
            weight = 1.15f,
            palette = palette,
            onTap = onSwitchLanguage,
            onLongPress = onShowSystemImePicker,
        )

        // Comma
        CharacterKey(
            label = comma,
            hint = null,
            variants = if (isChinesePunct) listOf("，", "、", ",") else emptyList(),
            palette = palette,
            rootCoords = rootCoords,
            weight = 0.85f,
            onTap = { onKeyInput(comma) },
            onShowPopup = onShowPopup,
            onUpdatePopup = onUpdatePopup,
            onDismissPopup = onDismissPopup,
        )

        // Spacebar with Left/Right Swipe to switch Español ⇄ Pinyin
        SpacebarKey(
            language = uiState.language,
            hanziActive = uiState.language == KeyboardLanguage.PINYIN && settings.hanziConversionEnabled,
            swipeEnabled = settings.spacebarSwipeToSwitch,
            palette = palette,
            weight = 3.8f,
            onSpace = onSpace,
            onSwipeSwitch = onSwitchLanguage,
        )

        // Period with long-press punctuation
        CharacterKey(
            label = period,
            hint = null,
            variants = periodVariants,
            palette = palette,
            rootCoords = rootCoords,
            weight = 0.85f,
            onTap = { onKeyInput(period) },
            onShowPopup = onShowPopup,
            onUpdatePopup = onUpdatePopup,
            onDismissPopup = onDismissPopup,
        )

        // Enter / Action key
        EnterActionKey(
            imeAction = uiState.imeAction,
            hasComposing = uiState.hanziComposing.isNotEmpty(),
            weight = 1.55f,
            palette = palette,
            onClick = onEnter,
        )
    }
}

@Composable
private fun RowScope.CharacterKey(
    label: String,
    hint: String?,
    variants: List<String>,
    palette: KeyboardPalette,
    rootCoords: LayoutCoordinates?,
    weight: Float = 1f,
    compact: Boolean = false,
    onTap: () -> Unit,
    onShowPopup: (Rect, List<String>) -> Unit,
    onUpdatePopup: (Float) -> Unit,
    onDismissPopup: (Boolean) -> Unit,
) {
    var isPressed by remember { mutableStateOf(false) }
    var keyRect by remember { mutableStateOf(Rect.Zero) }
    val density = LocalDensity.current

    val currentVariants by rememberUpdatedState(variants)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnShowPopup by rememberUpdatedState(onShowPopup)
    val currentOnUpdatePopup by rememberUpdatedState(onUpdatePopup)
    val currentOnDismissPopup by rememberUpdatedState(onDismissPopup)

    val bgColor = if (isPressed) palette.keyPressed else palette.keyBackground

    Box(
        modifier = Modifier
            .weight(weight)
            .fillMaxHeight()
            .onGloballyPositioned { coords ->
                rootCoords?.let { root ->
                    if (root.isAttached && coords.isAttached) {
                        keyRect = root.localBoundingBoxOf(coords, clipBounds = false)
                    }
                }
            }
            .shadow(elevation = 1.dp, shape = RoundedCornerShape(7.dp), clip = false)
            .clip(RoundedCornerShape(7.dp))
            .background(bgColor)
            .pointerInput(label) {
                val dragStartThresholdPx = with(density) { 8.dp.toPx() }
                coroutineScope {
                    val gestureScope = this
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        isPressed = true
                        var popupActive = false
                        var movedAfterPopup = false
                        val downX = down.position.x
                        val longPressJob = gestureScope.launch {
                            delay(320L)
                            if (currentVariants.isNotEmpty() && keyRect != Rect.Zero) {
                                popupActive = true
                                currentOnShowPopup(keyRect, currentVariants)
                            }
                        }

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    longPressJob.cancel()
                                    if (popupActive) {
                                        currentOnDismissPopup(true)
                                    } else {
                                        currentOnTap()
                                    }
                                    break
                                } else if (popupActive) {
                                    change.consume()
                                    if (!movedAfterPopup && abs(change.position.x - downX) > dragStartThresholdPx) {
                                        movedAfterPopup = true
                                    }
                                    if (movedAfterPopup) {
                                        currentOnUpdatePopup(keyRect.left + change.position.x)
                                    }
                                }
                            }
                        } finally {
                            longPressJob.cancel()
                            isPressed = false
                            if (popupActive) {
                                currentOnDismissPopup(false)
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (hint != null) {
            Text(
                text = hint,
                color = palette.hintText,
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 1.dp, end = 4.dp),
            )
        }
        Text(
            text = label,
            color = palette.keyText,
            fontSize = if (compact) 16.sp else 20.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun RowScope.ShiftKey(
    shiftState: ShiftState,
    palette: KeyboardPalette,
    onClick: () -> Unit,
) {
    val active = shiftState != ShiftState.OFF
    val bgColor by animateColorAsState(
        targetValue = if (active) palette.chipActiveBackground else palette.specialKeyBackground,
        label = "shiftBg",
    )
    val contentColor = if (active) palette.chipActiveText else palette.keyText

    Box(
        modifier = Modifier
            .weight(1.45f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(7.dp))
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.KeyboardCapslock,
                contentDescription = "Mayúsculas",
                tint = contentColor,
                modifier = Modifier.size(22.dp),
            )
            if (shiftState == ShiftState.CAPS_LOCK) {
                Box(
                    modifier = Modifier
                        .width(12.dp)
                        .height(2.dp)
                        .background(contentColor, RoundedCornerShape(1.dp)),
                )
            }
        }
    }
}

@Composable
private fun RowScope.BackspaceKey(
    palette: KeyboardPalette,
    onBackspace: () -> Unit,
) {
    var isPressed by remember { mutableStateOf(false) }
    val currentOnBackspace by rememberUpdatedState(onBackspace)
    val bgColor = if (isPressed) palette.specialKeyPressed else palette.specialKeyBackground

    Box(
        modifier = Modifier
            .weight(1.45f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(7.dp))
            .background(bgColor)
            .pointerInput(Unit) {
                coroutineScope {
                    val gestureScope = this
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        isPressed = true
                        currentOnBackspace()
                        val repeatJob = gestureScope.launch {
                            delay(420L)
                            while (true) {
                                currentOnBackspace()
                                delay(65L)
                            }
                        }
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    repeatJob.cancel()
                                    break
                                }
                            }
                        } finally {
                            repeatJob.cancel()
                            isPressed = false
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.Backspace,
            contentDescription = "Borrar",
            tint = palette.keyText,
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
private fun RowScope.SpecialTextKey(
    label: String,
    weight: Float,
    palette: KeyboardPalette,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .weight(weight)
            .fillMaxHeight()
            .clip(RoundedCornerShape(7.dp))
            .background(palette.specialKeyBackground)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = palette.keyText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun RowScope.LanguageSwitchKey(
    language: KeyboardLanguage,
    weight: Float,
    palette: KeyboardPalette,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
) {
    var isPressed by remember { mutableStateOf(false) }
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val bgColor = if (isPressed) palette.specialKeyPressed else palette.specialKeyBackground

    Box(
        modifier = Modifier
            .weight(weight)
            .fillMaxHeight()
            .clip(RoundedCornerShape(7.dp))
            .background(bgColor)
            .pointerInput(Unit) {
                coroutineScope {
                    val gestureScope = this
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        isPressed = true
                        var longPressed = false
                        val job = gestureScope.launch {
                            delay(450L)
                            longPressed = true
                            currentOnLongPress()
                        }
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    job.cancel()
                                    if (!longPressed) {
                                        currentOnTap()
                                    }
                                    break
                                }
                            }
                        } finally {
                            job.cancel()
                            isPressed = false
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Language,
                contentDescription = "Cambiar idioma",
                tint = palette.keyText,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = language.shortLabel,
                color = palette.keyText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun RowScope.SpacebarKey(
    language: KeyboardLanguage,
    hanziActive: Boolean,
    swipeEnabled: Boolean,
    palette: KeyboardPalette,
    weight: Float,
    onSpace: () -> Unit,
    onSwipeSwitch: () -> Unit,
) {
    var isPressed by remember { mutableStateOf(false) }
    var dragPreviewPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current

    val currentSwipeEnabled by rememberUpdatedState(swipeEnabled)
    val currentOnSpace by rememberUpdatedState(onSpace)
    val currentOnSwipeSwitch by rememberUpdatedState(onSwipeSwitch)

    val labelText = when {
        language == KeyboardLanguage.SPANISH -> if (swipeEnabled) "‹  Español  ›" else "Español"
        hanziActive -> if (swipeEnabled) "‹  Pinyin · 汉字  ›" else "Pinyin · 汉字"
        else -> if (swipeEnabled) "‹  Pīnyīn  ›" else "Pīnyīn"
    }

    val bgColor = if (isPressed) palette.keyPressed else palette.keyBackground

    Box(
        modifier = Modifier
            .weight(weight)
            .fillMaxHeight()
            .shadow(elevation = 1.dp, shape = RoundedCornerShape(7.dp), clip = false)
            .clip(RoundedCornerShape(7.dp))
            .background(bgColor)
            .pointerInput(Unit) {
                val swipeThresholdPx = with(density) { 32.dp.toPx() }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    val startX = down.position.x
                    var switched = false
                    dragPreviewPx = 0f

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (!switched) {
                                    currentOnSpace()
                                }
                                break
                            }
                            if (currentSwipeEnabled) {
                                val dx = change.position.x - startX
                                dragPreviewPx = dx.coerceIn(-24f, 24f)
                                if (!switched && abs(dx) >= swipeThresholdPx) {
                                    switched = true
                                    change.consume()
                                    currentOnSwipeSwitch()
                                }
                            }
                        }
                    } finally {
                        isPressed = false
                        dragPreviewPx = 0f
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.offset { IntOffset(dragPreviewPx.roundToInt(), 0) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!swipeEnabled) {
                Icon(
                    imageVector = Icons.Rounded.SpaceBar,
                    contentDescription = "Espacio",
                    tint = palette.hintText,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = labelText,
                color = palette.hintText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun RowScope.EnterActionKey(
    imeAction: Int,
    hasComposing: Boolean,
    weight: Float,
    palette: KeyboardPalette,
    onClick: () -> Unit,
) {
    val icon: ImageVector = when {
        hasComposing -> Icons.Rounded.Done
        imeAction == EditorInfo.IME_ACTION_SEARCH -> Icons.Rounded.Search
        imeAction == EditorInfo.IME_ACTION_SEND -> Icons.AutoMirrored.Rounded.Send
        imeAction == EditorInfo.IME_ACTION_DONE -> Icons.Rounded.Done
        else -> Icons.AutoMirrored.Rounded.KeyboardReturn
    }

    Box(
        modifier = Modifier
            .weight(weight)
            .fillMaxHeight()
            .clip(RoundedCornerShape(7.dp))
            .background(palette.actionKeyBackground)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = "Intro",
            tint = palette.actionKeyContent,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun AccentPopupOverlay(
    popup: AccentPopupState,
    palette: KeyboardPalette,
) {
    val density = LocalDensity.current
    val cellWidthDp = with(density) { popup.cellWidthPx.toDp() }
    val paddingDp = with(density) { popup.popupPaddingPx.toDp() }

    Surface(
        modifier = Modifier
            .offset {
                IntOffset(
                    x = popup.popupLeftPx.roundToInt(),
                    y = popup.popupTopPx.roundToInt(),
                )
            }
            .shadow(elevation = 8.dp, shape = RoundedCornerShape(12.dp))
            .border(1.dp, palette.divider, RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        color = palette.popupBackground,
    ) {
        Row(
            modifier = Modifier.padding(paddingDp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            popup.variants.forEachIndexed { index, ch ->
                val selected = index == popup.selectedIndex
                Box(
                    modifier = Modifier
                        .width(cellWidthDp)
                        .height(42.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) palette.popupHighlight else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = ch,
                        color = if (selected) palette.popupHighlightText else palette.keyText,
                        fontSize = 21.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
