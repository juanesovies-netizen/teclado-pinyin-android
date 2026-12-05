package com.pinyin.keyboard.ime

import android.view.HapticFeedbackConstants
import android.view.inputmethod.EditorInfo
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.pinyin.keyboard.engine.TranslationLanguage
import com.pinyin.keyboard.engine.TranslationLanguages
import com.pinyin.keyboard.settings.KeyboardLanguage
import com.pinyin.keyboard.settings.KeyboardSettings
import com.pinyin.keyboard.settings.KeyboardThemeMode
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private data class KeyboardPalette(
    val borderless: Boolean,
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
    val chevronText: Color,
    val chipBackground: Color,
    val chipActiveBackground: Color,
    val chipActiveText: Color,
    val popupBackground: Color,
    val popupHighlight: Color,
    val popupHighlightText: Color,
    val divider: Color,
)

private val OledBlackPalette = KeyboardPalette(
    borderless = true,
    background = Color(0xFF000000),
    toolbarBackground = Color(0xFF000000),
    keyBackground = Color.Transparent,
    keyPressed = Color(0xFF222222),
    specialKeyBackground = Color.Transparent,
    specialKeyPressed = Color(0xFF222222),
    actionKeyBackground = Color.Transparent,
    actionKeyContent = Color(0xFFFFFFFF),
    keyText = Color(0xFFFFFFFF),
    hintText = Color(0xFF8C8C8C),
    chevronText = Color(0xFF7A7A7A),
    chipBackground = Color.Transparent,
    chipActiveBackground = Color(0xFF1A2A3A),
    chipActiveText = Color(0xFF7CC4FA),
    popupBackground = Color(0xFF1C1C1E),
    popupHighlight = Color(0xFF3A7BD5),
    popupHighlightText = Color(0xFFFFFFFF),
    divider = Color(0xFF262626),
)

private val DarkKeyboardPalette = KeyboardPalette(
    borderless = false,
    background = Color(0xFF14171C),
    toolbarBackground = Color(0xFF1A1F26),
    keyBackground = Color(0xFF29303A),
    keyPressed = Color(0xFF3C4655),
    specialKeyBackground = Color(0xFF20262F),
    specialKeyPressed = Color(0xFF323B48),
    actionKeyBackground = Color(0xFF4BA0D0),
    actionKeyContent = Color(0xFF071E2C),
    keyText = Color(0xFFF2F5F8),
    hintText = Color(0xFF8F9CA9),
    chevronText = Color(0xFF7E8C9A),
    chipBackground = Color(0xFF272F39),
    chipActiveBackground = Color(0xFF4BA0D0),
    chipActiveText = Color(0xFF071E2C),
    popupBackground = Color(0xFF2D3540),
    popupHighlight = Color(0xFF4BA0D0),
    popupHighlightText = Color(0xFF071E2C),
    divider = Color(0xFF2E3742),
)

private val LightKeyboardPalette = KeyboardPalette(
    borderless = false,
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
    chevronText = Color(0xFF7B8896),
    chipBackground = Color(0xFFE1E9F1),
    chipActiveBackground = Color(0xFF005B7F),
    chipActiveText = Color(0xFFFFFFFF),
    popupBackground = Color(0xFFFFFFFF),
    popupHighlight = Color(0xFF005B7F),
    popupHighlightText = Color(0xFFFFFFFF),
    divider = Color(0xFFD0D9E3),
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

private val ROW_HEIGHT = 54.dp
private val NUMBER_ROW_HEIGHT = 46.dp
private val TOOLBAR_HEIGHT = 44.dp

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
    onSwitchLanguage: (Boolean) -> Unit,
    onShowSystemImePicker: () -> Unit,
    onToggleHanzi: () -> Unit,
    onToneMarkTap: (Int) -> Unit,
    onToneVariantSelected: (String) -> Unit,
    onUmlautTap: () -> Unit,
    onHanziSelected: (HanziCandidate) -> Unit,
    onLatinSuggestionSelected: (WordSuggestionChip) -> Unit,
    onChineseNextWordSelected: (String) -> Unit,
    onToggleTranslator: () -> Unit,
    onCloseTranslator: () -> Unit,
    onOpenTranslatorPicker: (TranslatorPickerTarget) -> Unit,
    onCloseTranslatorPicker: () -> Unit,
    onSelectTranslatorLanguage: (String) -> Unit,
    onSwapTranslatorLanguages: () -> Unit,
    onClearTranslatorInput: () -> Unit,
    onInsertTranslation: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val palette = when (settings.themeMode) {
        KeyboardThemeMode.OLED_BLACK -> OledBlackPalette
        KeyboardThemeMode.DARK -> DarkKeyboardPalette
        KeyboardThemeMode.LIGHT -> LightKeyboardPalette
    }
    val view = LocalView.current
    val density = LocalDensity.current

    var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var rootWidthPx by rememberIntState(0)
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

    val rowGap = if (palette.borderless) 2.dp else 5.dp
    val keyGap = if (palette.borderless) 0.dp else 4.dp
    val sidePad = if (palette.borderless) 2.dp else 4.dp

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
                .padding(bottom = 4.dp),
        ) {
            // Inline Online Translator Panel or 100+ Language Picker (when active)
            if (uiState.translator.isActive) {
                if (uiState.translator.pickerTarget != TranslatorPickerTarget.NONE) {
                    TranslatorLanguagePicker(
                        translator = uiState.translator,
                        palette = palette,
                        onSelectLanguage = { code ->
                            performKeyHaptic()
                            onSelectTranslatorLanguage(code)
                        },
                        onClosePicker = {
                            performKeyHaptic()
                            onCloseTranslatorPicker()
                        },
                    )
                } else {
                    TranslatorPanel(
                        translator = uiState.translator,
                        palette = palette,
                        onOpenPicker = { target ->
                            performKeyHaptic()
                            onOpenTranslatorPicker(target)
                        },
                        onSwapLanguages = {
                            performKeyHaptic()
                            onSwapTranslatorLanguages()
                        },
                        onClearInput = {
                            performKeyHaptic()
                            onClearTranslatorInput()
                        },
                        onInsertTranslation = { useRomanization ->
                            performKeyHaptic()
                            onInsertTranslation(useRomanization)
                        },
                        onRetry = {
                            performKeyHaptic()
                            onEnter()
                        },
                        onClose = {
                            performKeyHaptic()
                            onCloseTranslator()
                        },
                    )
                }
            }

            // Top Smart Bar: Suggestions / Hanzi candidates / Tone Bar / Quick mode & settings
            KeyboardToolbar(
                uiState = uiState,
                settings = settings,
                palette = palette,
                onHanziSelected = {
                    performKeyHaptic()
                    onHanziSelected(it)
                },
                onLatinSuggestionSelected = {
                    performKeyHaptic()
                    onLatinSuggestionSelected(it)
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
                onToggleTranslator = {
                    performKeyHaptic()
                    onToggleTranslator()
                },
                onOpenSettings = {
                    performKeyHaptic()
                    onOpenSettings()
                },
            )

            // Number Row (1 2 3 4 5 6 7 8 9 0) — aligned 1:1 with q..p
            val showNumbers = !uiState.isSymbolMode && (
                settings.showNumberRow ||
                    (uiState.language == KeyboardLanguage.PINYIN && settings.toneInputMode.supportsNumberToTone)
                )
            if (showNumbers) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(NUMBER_ROW_HEIGHT)
                        .padding(horizontal = sidePad),
                    horizontalArrangement = Arrangement.spacedBy(keyGap),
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
                            fontSizeSp = 16,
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
                Spacer(modifier = Modifier.height(rowGap))
            }

            if (uiState.isSymbolMode) {
                SymbolsKeyboardBody(
                    symbolPage = uiState.symbolPage,
                    palette = palette,
                    rootCoords = rootCoords,
                    sidePad = sidePad,
                    keyGap = keyGap,
                    rowGap = rowGap,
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
                    sidePad = sidePad,
                    keyGap = keyGap,
                    rowGap = rowGap,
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

            Spacer(modifier = Modifier.height(rowGap))

            // Bottom Control Row: 123 | 🌐 | , | < Español / Pīnyīn > | . (¿) | ↵
            BottomRow(
                uiState = uiState,
                settings = settings,
                palette = palette,
                rootCoords = rootCoords,
                sidePad = sidePad,
                keyGap = keyGap,
                onToggleSymbols = {
                    performKeyHaptic()
                    onToggleSymbols()
                },
                onSwitchLanguage = { forward ->
                    performKeyHaptic(isLongPress = true)
                    onSwitchLanguage(forward)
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
private fun rememberIntState(initial: Int) = remember { mutableIntStateOf(initial) }

@Composable
private fun KeyboardToolbar(
    uiState: KeyboardUiState,
    settings: KeyboardSettings,
    palette: KeyboardPalette,
    onHanziSelected: (HanziCandidate) -> Unit,
    onLatinSuggestionSelected: (WordSuggestionChip) -> Unit,
    onChineseNextWordSelected: (String) -> Unit,
    onToneMarkTap: (Int) -> Unit,
    onToneVariantSelected: (String) -> Unit,
    onUmlautTap: () -> Unit,
    onToggleHanzi: () -> Unit,
    onToggleTranslator: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(TOOLBAR_HEIGHT)
            .background(palette.toolbarBackground)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (uiState.language == KeyboardLanguage.SPANISH || uiState.language == KeyboardLanguage.ENGLISH) {
            // Fixed 3-slot suggestion bar (Left | Center | Right) for Spanish & English
            val slots = uiState.latinSuggestions
            if (slots.hasAny) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LatinSuggestionSlot(
                        chip = slots.left,
                        isCenter = false,
                        palette = palette,
                        onSelect = onLatinSuggestionSelected,
                    )
                    LatinSuggestionSlot(
                        chip = slots.center,
                        isCenter = true,
                        palette = palette,
                        onSelect = onLatinSuggestionSelected,
                    )
                    LatinSuggestionSlot(
                        chip = slots.right,
                        isCenter = false,
                        palette = palette,
                        onSelect = onLatinSuggestionSelected,
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = if (uiState.language == KeyboardLanguage.ENGLISH) "English" else "Español",
                        color = palette.hintText,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
        } else {
            // Horizontally scrollable candidate / tone / prediction bar for Chinese (Pinyin & Hanzi)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (palette.borderless) 4.dp else 6.dp),
            ) {
                when {
                    // 1. Active Hanzi composition candidates
                    settings.hanziConversionEnabled && uiState.hanziComposing.isNotEmpty() -> {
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
                                    fontSizeSp = 19,
                                    onClick = { onHanziSelected(candidate) },
                                )
                            }
                        }
                    }

                    // 2. Pinyin Tone Bar mode (when actively typing a syllable)
                    settings.toneInputMode.supportsToneBar && uiState.toneVariants.isNotEmpty() -> {
                        uiState.toneVariants.forEach { variant ->
                            ToolbarChip(
                                text = variant,
                                highlighted = false,
                                palette = palette,
                                fontSizeSp = 17,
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
                                fontSizeSp = 16,
                                onClick = onUmlautTap,
                            )
                        }
                    }

                    // 3. Chinese next-word suggestions (works in BOTH Hanzi 汉字 and Pinyin with tones!)
                    settings.nextWordPredictionsEnabled && uiState.chineseNextSuggestions.isNotEmpty() -> {
                        val chipFontSize = if (settings.hanziConversionEnabled) 18 else 16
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

                    // 4. Pinyin Tone Bar idle tone marks
                    settings.toneInputMode.supportsToneBar -> {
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
                            fontSizeSp = 16,
                            onClick = onUmlautTap,
                        )
                    }

                    // 5. Informational status hint in Pinyin mode
                    else -> {
                        val hintText = when {
                            settings.hanziConversionEnabled -> "Pinyin → 汉字"
                            settings.toneInputMode.supportsNumberToTone -> "ni3 → nǐ · lv4 → lǜ"
                            else -> "Mantén vocal (a e i o u v)"
                        }
                        Text(
                            text = hintText,
                            color = palette.hintText,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(4.dp))

        // Right quick controls: Pinyin/Hanzi toggle pill (when in Pinyin) + Translator aあ + Settings gear
        if (uiState.language == KeyboardLanguage.PINYIN) {
            ToolbarChip(
                text = if (settings.hanziConversionEnabled) "汉字" else "Pīnyīn",
                highlighted = settings.hanziConversionEnabled,
                palette = palette,
                fontSizeSp = 13,
                onClick = onToggleHanzi,
            )
            Spacer(modifier = Modifier.width(2.dp))
        }

        if (settings.onlineTranslatorEnabled) {
            val translatorActive = uiState.translator.isActive
            Box(
                modifier = Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (translatorActive) palette.chipActiveBackground else Color.Transparent)
                    .clickable(onClick = onToggleTranslator)
                    .padding(horizontal = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "aあ",
                    color = if (translatorActive) palette.chipActiveText else palette.hintText,
                    fontSize = 14.sp,
                    fontWeight = if (translatorActive) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.width(1.dp))
        }

        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onOpenSettings),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = "Ajustes",
                tint = palette.hintText,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun TranslatorPanel(
    translator: TranslatorUiState,
    palette: KeyboardPalette,
    onOpenPicker: (TranslatorPickerTarget) -> Unit,
    onSwapLanguages: () -> Unit,
    onClearInput: () -> Unit,
    onInsertTranslation: (useRomanization: Boolean) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    val panelBg = if (palette.borderless) Color(0xFF0C0C0E) else palette.toolbarBackground
    val pillBg = if (palette.borderless) Color(0xFF1A1A1E) else palette.chipBackground
    val inputBg = if (palette.borderless) Color(0xFF141417) else palette.keyBackground
    val sourceLang = TranslationLanguages.findByCode(translator.sourceLangCode)
    val targetLang = TranslationLanguages.findByCode(translator.targetLangCode)

    val sourceLabel = if (translator.sourceLangCode == "auto" && !translator.detectedSourceCode.isNullOrBlank()) {
        val detected = TranslationLanguages.findByCode(translator.detectedSourceCode)
        "Auto (${detected.shortName})"
    } else if (translator.sourceLangCode == "auto") {
        "Auto"
    } else {
        sourceLang.displayName
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(panelBg)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        // Row 1: Language pair selector + Swap + Close
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TranslatorLangPill(
                label = sourceLabel,
                background = pillBg,
                textColor = palette.keyText,
                hintColor = palette.hintText,
                modifier = Modifier.weight(1f),
                onClick = { onOpenPicker(TranslatorPickerTarget.SOURCE) },
            )

            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onSwapLanguages),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = "Intercambiar idiomas",
                    tint = palette.chipActiveText,
                    modifier = Modifier.size(19.dp),
                )
            }

            TranslatorLangPill(
                label = targetLang.displayName,
                background = pillBg,
                textColor = palette.keyText,
                hintColor = palette.hintText,
                modifier = Modifier.weight(1f),
                onClick = { onOpenPicker(TranslatorPickerTarget.TARGET) },
            )

            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Cerrar traductor",
                    tint = palette.hintText,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Row 2: Live Source Text Box
        val inputScrollState = rememberScrollState()
        LaunchedEffect(translator.inputText) {
            inputScrollState.scrollTo(inputScrollState.maxValue)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(inputBg)
                .border(1.dp, palette.divider, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(inputScrollState),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (translator.inputText.isEmpty()) {
                    Text(
                        text = "Escribe aquí para traducir...",
                        color = palette.hintText,
                        fontSize = 14.sp,
                        maxLines = 1,
                    )
                } else {
                    Text(
                        text = "${translator.inputText}|",
                        color = palette.keyText,
                        fontSize = 14.sp,
                        maxLines = 1,
                    )
                }
            }
            if (translator.inputText.isNotEmpty()) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onClearInput),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Borrar texto",
                        tint = palette.hintText,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }

        // Row 3: Live Translation Result + Pinyin / Insert actions
        if (translator.isLoading || translator.errorMessage != null || translator.translatedText.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(pillBg)
                    .clickable(enabled = translator.translatedText.isNotEmpty()) {
                        onInsertTranslation(false)
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    when {
                        translator.errorMessage != null -> {
                            Text(
                                text = translator.errorMessage,
                                color = Color(0xFFFF8A80),
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        translator.translatedText.isNotEmpty() -> {
                            Text(
                                text = translator.translatedText,
                                color = palette.keyText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!translator.romanization.isNullOrBlank()) {
                                Text(
                                    text = translator.romanization,
                                    color = palette.chipActiveText,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        else -> {
                            Text(
                                text = "Traduciendo...",
                                color = palette.hintText,
                                fontSize = 13.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }

                if (translator.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = palette.chipActiveText,
                    )
                } else if (translator.errorMessage != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.chipActiveBackground)
                            .clickable(onClick = onRetry)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Reintentar",
                            color = palette.chipActiveText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                } else if (translator.translatedText.isNotEmpty()) {
                    if (!translator.romanization.isNullOrBlank()) {
                        val romanLabel = if (TranslationLanguages.isChineseCode(translator.targetLangCode)) {
                            "Pīnyīn"
                        } else {
                            "ABC"
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .border(1.dp, palette.chipActiveText.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                .clickable { onInsertTranslation(true) }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = romanLabel,
                                color = palette.chipActiveText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.chipActiveBackground)
                            .clickable { onInsertTranslation(false) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Insertar traducción",
                            tint = palette.chipActiveText,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
    HorizontalDivider(color = palette.divider, thickness = 0.5.dp)
}

@Composable
private fun TranslatorLangPill(
    label: String,
    background: Color,
    textColor: Color,
    hintColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .height(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Icon(
            imageVector = Icons.Rounded.ArrowDropDown,
            contentDescription = null,
            tint = hintColor,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun TranslatorLanguagePicker(
    translator: TranslatorUiState,
    palette: KeyboardPalette,
    onSelectLanguage: (String) -> Unit,
    onClosePicker: () -> Unit,
) {
    val isSource = translator.pickerTarget == TranslatorPickerTarget.SOURCE
    val selectedCode = if (isSource) translator.sourceLangCode else translator.targetLangCode
    val filtered = remember(translator.pickerQuery, isSource) {
        TranslationLanguages.search(translator.pickerQuery, includeAuto = isSource)
    }
    val panelBg = if (palette.borderless) Color(0xFF0C0C0E) else palette.toolbarBackground
    val inputBg = if (palette.borderless) Color(0xFF16161A) else palette.keyBackground

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .background(panelBg)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        // Search header (type directly on keyboard to filter 100+ languages!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClosePicker),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Volver",
                    tint = palette.hintText,
                    modifier = Modifier.size(18.dp),
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(inputBg)
                    .border(1.dp, palette.divider, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = palette.hintText,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = if (translator.pickerQuery.isEmpty()) {
                        if (isSource) "Idioma origen (escribe para buscar...)" else "Traducir a (escribe para buscar...)"
                    } else {
                        "${translator.pickerQuery}|"
                    },
                    color = if (translator.pickerQuery.isEmpty()) palette.hintText else palette.keyText,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Quick pinned favorites row when search query is empty
        if (translator.pickerQuery.isEmpty()) {
            val quickLangs: List<TranslationLanguage> = if (isSource) {
                listOf(TranslationLanguages.AUTO) + TranslationLanguages.PINNED_TARGETS
            } else {
                TranslationLanguages.PINNED_TARGETS
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                quickLangs.forEach { lang ->
                    val isSelected = lang.code.equals(selectedCode, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isSelected) palette.chipActiveBackground
                                else if (palette.borderless) Color(0xFF1A1A1E) else palette.chipBackground
                            )
                            .clickable { onSelectLanguage(lang.code) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (lang.code == "auto") "Auto" else lang.displayName,
                            color = if (isSelected) palette.chipActiveText else palette.keyText,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Full scrollable list of 100+ languages
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(filtered, key = { it.code }) { lang ->
                val isSelected = lang.code.equals(selectedCode, ignoreCase = true)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSelected) palette.chipActiveBackground.copy(alpha = 0.7f) else Color.Transparent)
                        .clickable { onSelectLanguage(lang.code) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = lang.displayName,
                        color = if (isSelected) palette.chipActiveText else palette.keyText,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = lang.shortName,
                        color = if (isSelected) palette.chipActiveText else palette.hintText,
                        fontSize = 12.sp,
                    )
                }
            }
            if (filtered.isEmpty()) {
                item {
                    Text(
                        text = "Sin idiomas para \"${translator.pickerQuery}\"",
                        color = palette.hintText,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
    HorizontalDivider(color = palette.divider, thickness = 0.5.dp)
}

@Composable
private fun RowScope.LatinSuggestionSlot(
    chip: WordSuggestionChip?,
    isCenter: Boolean,
    palette: KeyboardPalette,
    onSelect: (WordSuggestionChip) -> Unit,
) {
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .then(
                if (chip != null) {
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelect(chip) }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (chip != null) {
            val isHighlighted = isCenter && chip.isAutocorrect
            val textColor = when {
                isHighlighted && !palette.borderless -> palette.chipActiveBackground
                isCenter -> palette.keyText
                else -> palette.keyText.copy(alpha = 0.90f)
            }
            Text(
                text = chip.text,
                color = textColor,
                fontSize = 17.sp,
                fontWeight = if (isHighlighted || isCenter) FontWeight.SemiBold else FontWeight.Normal,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
    muted: Boolean = false,
    onClick: () -> Unit,
) {
    val bg = when {
        highlighted -> palette.chipActiveBackground
        palette.borderless -> Color.Transparent
        else -> palette.chipBackground
    }
    val fg = when {
        highlighted -> palette.chipActiveText
        muted -> palette.keyText.copy(alpha = 0.78f)
        else -> palette.keyText
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = if (palette.borderless) 12.dp else 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = fontSizeSp.sp,
            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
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
    sidePad: androidx.compose.ui.unit.Dp,
    keyGap: androidx.compose.ui.unit.Dp,
    rowGap: androidx.compose.ui.unit.Dp,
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

    // Keep Spanish keys ultra-clean like the reference SwiftKey screenshots; show subtle tone hint on Pinyin vowels
    fun hintFor(baseKey: String): String? {
        if (!allowLongPress || !isPinyin) return null
        return when (baseKey) {
            "a" -> "ā"
            "e" -> "ē"
            "i" -> "ī"
            "o" -> "ō"
            "u" -> "ū"
            "v" -> "ü"
            else -> null
        }
    }

    // Row 1: q w e r t y u i o p (10 equal columns)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT)
            .padding(horizontal = sidePad),
        horizontalArrangement = Arrangement.spacedBy(keyGap),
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

    Spacer(modifier = Modifier.height(rowGap))

    // Row 2: Spanish has 10 keys (a..ñ), English & Pinyin have 9 keys (a..l) centered with 1/10 width
    val hasEnyeRow = uiState.language == KeyboardLanguage.SPANISH
    val row2Keys = if (hasEnyeRow) SPANISH_ROW_2 else PINYIN_ROW_2
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT)
            .padding(horizontal = if (hasEnyeRow) sidePad else 18.dp),
        horizontalArrangement = Arrangement.spacedBy(keyGap),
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

    Spacer(modifier = Modifier.height(rowGap))

    // Row 3: Shift (1.5) | z x c v b n m (7 x 1.0) | Backspace (1.5) -> total 10.0!
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT)
            .padding(horizontal = sidePad),
        horizontalArrangement = Arrangement.spacedBy(keyGap),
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
    sidePad: androidx.compose.ui.unit.Dp,
    keyGap: androidx.compose.ui.unit.Dp,
    rowGap: androidx.compose.ui.unit.Dp,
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
            .height(ROW_HEIGHT)
            .padding(horizontal = sidePad),
        horizontalArrangement = Arrangement.spacedBy(keyGap),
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

    Spacer(modifier = Modifier.height(rowGap))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT)
            .padding(horizontal = sidePad),
        horizontalArrangement = Arrangement.spacedBy(keyGap),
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

    Spacer(modifier = Modifier.height(rowGap))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT)
            .padding(horizontal = sidePad),
        horizontalArrangement = Arrangement.spacedBy(keyGap),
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
    sidePad: androidx.compose.ui.unit.Dp,
    keyGap: androidx.compose.ui.unit.Dp,
    onToggleSymbols: () -> Unit,
    onSwitchLanguage: (Boolean) -> Unit,
    onShowSystemImePicker: () -> Unit,
    onSpace: () -> Unit,
    onKeyInput: (String) -> Unit,
    onEnter: () -> Unit,
    onShowPopup: (Rect, List<String>) -> Unit,
    onUpdatePopup: (Float) -> Unit,
    onDismissPopup: (Boolean) -> Unit,
) {
    val isChinesePunct = uiState.language == KeyboardLanguage.PINYIN && settings.hanziConversionEnabled
    val isEnglish = uiState.language == KeyboardLanguage.ENGLISH
    val comma = if (isChinesePunct) "，" else ","
    val commaVariants = when {
        isChinesePunct -> listOf("，", "、", ",")
        isEnglish -> listOf("'", ",")
        else -> emptyList()
    }
    val period = if (isChinesePunct) "。" else "."
    val periodHint = when {
        isChinesePunct -> "？"
        isEnglish -> "?"
        else -> "¿"
    }
    val periodVariants = when {
        isChinesePunct -> listOf("。", "？", "！", "、", "…", ".")
        isEnglish -> listOf("?", "!", "'", "\"", "…", ".")
        else -> listOf("¿", "?", "¡", "!", "…", ".")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT)
            .padding(horizontal = sidePad),
        horizontalArrangement = Arrangement.spacedBy(keyGap),
    ) {
        // 123 / ABC toggle
        SpecialTextKey(
            label = if (uiState.isSymbolMode) "ABC" else "123",
            weight = 1.15f,
            palette = palette,
            onClick = onToggleSymbols,
        )

        // Language switch key (tap = cycle language, long-press = Android IME picker)
        LanguageSwitchKey(
            language = uiState.language,
            weight = 0.95f,
            palette = palette,
            onTap = { onSwitchLanguage(true) },
            onLongPress = onShowSystemImePicker,
        )

        // Comma
        CharacterKey(
            label = comma,
            hint = null,
            variants = commaVariants,
            palette = palette,
            rootCoords = rootCoords,
            weight = 0.85f,
            fontSizeSp = 18,
            onTap = { onKeyInput(comma) },
            onShowPopup = onShowPopup,
            onUpdatePopup = onUpdatePopup,
            onDismissPopup = onDismissPopup,
        )

        // Wide SwiftKey-style Spacebar with < label > chevrons and directional 3-way horizontal swipe
        SpacebarKey(
            language = uiState.language,
            hanziActive = uiState.language == KeyboardLanguage.PINYIN && settings.hanziConversionEnabled,
            swipeEnabled = settings.spacebarSwipeToSwitch,
            palette = palette,
            weight = 4.1f,
            onSpace = onSpace,
            onSwipeSwitch = onSwitchLanguage,
        )

        // Period with centered top "¿" / "？" hint just like reference screenshot
        CharacterKey(
            label = period,
            hint = periodHint,
            centerTopHint = true,
            variants = periodVariants,
            palette = palette,
            rootCoords = rootCoords,
            weight = 0.85f,
            fontSizeSp = 19,
            onTap = { onKeyInput(period) },
            onShowPopup = onShowPopup,
            onUpdatePopup = onUpdatePopup,
            onDismissPopup = onDismissPopup,
        )

        // Enter / Return key
        EnterActionKey(
            imeAction = uiState.imeAction,
            hasComposing = uiState.hanziComposing.isNotEmpty(),
            weight = 1.45f,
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
    fontSizeSp: Int = 18,
    centerTopHint: Boolean = false,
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
    val keyModifier = Modifier
        .weight(weight)
        .fillMaxHeight()
        .onGloballyPositioned { coords ->
            rootCoords?.let { root ->
                if (root.isAttached && coords.isAttached) {
                    keyRect = root.localBoundingBoxOf(coords, clipBounds = false)
                }
            }
        }
        .then(
            if (palette.borderless) {
                Modifier
                    .padding(horizontal = 1.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(bgColor)
            } else {
                Modifier
                    .shadow(elevation = 1.dp, shape = RoundedCornerShape(7.dp), clip = false)
                    .clip(RoundedCornerShape(7.dp))
                    .background(bgColor)
            }
        )

    Box(
        modifier = keyModifier.pointerInput(label) {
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
                fontSize = if (centerTopHint) 11.sp else 9.sp,
                modifier = if (centerTopHint) {
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 4.dp)
                } else {
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 3.dp, end = 4.dp)
                },
            )
        }
        Text(
            text = label,
            color = palette.keyText,
            fontSize = fontSizeSp.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center,
            modifier = if (centerTopHint) Modifier.padding(top = 6.dp) else Modifier,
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
    val bgColor = if (!palette.borderless && active) palette.chipActiveBackground else palette.specialKeyBackground
    val iconColor = when {
        palette.borderless -> palette.keyText
        active -> palette.chipActiveText
        else -> palette.keyText
    }

    Box(
        modifier = Modifier
            .weight(1.5f)
            .fillMaxHeight()
            .padding(horizontal = 1.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // Custom SwiftKey-style hollow upward Shift arrow (filled when active, underlined when Caps Lock)
        Canvas(modifier = Modifier.size(24.dp)) {
            val w = size.width
            val h = size.height
            val arrowPath = Path().apply {
                moveTo(w * 0.50f, h * 0.14f)
                lineTo(w * 0.88f, h * 0.54f)
                lineTo(w * 0.68f, h * 0.54f)
                lineTo(w * 0.68f, h * 0.78f)
                lineTo(w * 0.32f, h * 0.78f)
                lineTo(w * 0.32f, h * 0.54f)
                lineTo(w * 0.12f, h * 0.54f)
                close()
            }
            if (active) {
                drawPath(path = arrowPath, color = iconColor, style = Fill)
            } else {
                drawPath(
                    path = arrowPath,
                    color = iconColor,
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            if (shiftState == ShiftState.CAPS_LOCK) {
                drawLine(
                    color = iconColor,
                    start = androidx.compose.ui.geometry.Offset(w * 0.28f, h * 0.92f),
                    end = androidx.compose.ui.geometry.Offset(w * 0.72f, h * 0.92f),
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round,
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
            .weight(1.5f)
            .fillMaxHeight()
            .padding(horizontal = 1.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(8.dp))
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
            imageVector = Icons.AutoMirrored.Outlined.Backspace,
            contentDescription = "Borrar",
            tint = palette.keyText,
            modifier = Modifier.size(23.dp),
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
            .padding(horizontal = 1.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(palette.specialKeyBackground)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = palette.keyText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Normal,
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
            .padding(horizontal = 1.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(8.dp))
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
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Outlined.Language,
                contentDescription = "Cambiar idioma (${language.shortLabel})",
                tint = palette.keyText,
                modifier = Modifier.size(21.dp),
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
    onSwipeSwitch: (Boolean) -> Unit,
) {
    var isPressed by remember { mutableStateOf(false) }
    var dragPreviewPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current

    val currentSwipeEnabled by rememberUpdatedState(swipeEnabled)
    val currentOnSpace by rememberUpdatedState(onSpace)
    val currentOnSwipeSwitch by rememberUpdatedState(onSwipeSwitch)

    val centerLabel = when {
        language == KeyboardLanguage.SPANISH -> "es"
        language == KeyboardLanguage.ENGLISH -> "en"
        hanziActive -> "py · 汉字"
        else -> "pīnyīn"
    }

    val bgColor = if (isPressed) palette.keyPressed else palette.keyBackground
    val spaceModifier = Modifier
        .weight(weight)
        .fillMaxHeight()
        .then(
            if (palette.borderless) {
                Modifier
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(bgColor)
            } else {
                Modifier
                    .shadow(elevation = 1.dp, shape = RoundedCornerShape(7.dp), clip = false)
                    .clip(RoundedCornerShape(7.dp))
                    .background(bgColor)
            }
        )

    Box(
        modifier = spaceModifier.pointerInput(Unit) {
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
                                currentOnSwipeSwitch(dx > 0f)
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .offset { IntOffset(dragPreviewPx.roundToInt(), 0) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (swipeEnabled) Arrangement.SpaceBetween else Arrangement.Center,
        ) {
            if (swipeEnabled) {
                Text(
                    text = "‹",
                    color = palette.chevronText,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Light,
                )
            }
            Text(
                text = centerLabel,
                color = if (palette.borderless) palette.keyText.copy(alpha = 0.88f) else palette.hintText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
            )
            if (swipeEnabled) {
                Text(
                    text = "›",
                    color = palette.chevronText,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Light,
                )
            }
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
            .padding(horizontal = 1.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(palette.actionKeyBackground)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = "Intro",
            tint = palette.actionKeyContent,
            modifier = Modifier.size(23.dp),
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
