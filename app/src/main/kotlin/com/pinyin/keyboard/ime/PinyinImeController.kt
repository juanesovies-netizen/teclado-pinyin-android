package com.pinyin.keyboard.ime

import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import com.pinyin.keyboard.engine.HanziCandidate
import com.pinyin.keyboard.engine.HanziDictionary
import com.pinyin.keyboard.engine.NextWordPredictor
import com.pinyin.keyboard.engine.PinyinToneEngine
import com.pinyin.keyboard.engine.SpanishAutocorrectEngine
import com.pinyin.keyboard.settings.KeyboardLanguage
import com.pinyin.keyboard.settings.KeyboardSettings
import com.pinyin.keyboard.settings.KeyboardSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ShiftState {
    OFF,
    ON,
    CAPS_LOCK,
}

data class WordSuggestionChip(
    val text: String,
    val isAutocorrect: Boolean = false,
    val isNextWord: Boolean = false,
)

private data class AutocorrectUndoState(
    val originalWord: String,
    val correctedWithSpace: String,
)

data class KeyboardUiState(
    val language: KeyboardLanguage = KeyboardLanguage.PINYIN,
    val shiftState: ShiftState = ShiftState.OFF,
    val isSymbolMode: Boolean = false,
    val symbolPage: Int = 0,
    val hanziComposing: String = "",
    val hanziComposingDisplay: String = "",
    val hanziCandidates: List<HanziCandidate> = emptyList(),
    val trailingSyllable: String = "",
    val toneVariants: List<String> = emptyList(),
    val chineseNextSuggestions: List<String> = emptyList(),
    val spanishCurrentWord: String = "",
    val spanishSuggestions: List<WordSuggestionChip> = emptyList(),
    val spanishAutoCorrection: String? = null,
    val imeAction: Int = EditorInfo.IME_ACTION_UNSPECIFIED,
) {
    val isUppercase: Boolean
        get() = shiftState != ShiftState.OFF
}

class PinyinImeController(
    private val settingsRepository: KeyboardSettingsRepository,
    private val dictionary: HanziDictionary,
    private val spanishAutocorrect: SpanishAutocorrectEngine,
    private val nextWordPredictor: NextWordPredictor,
) {
    val settings: StateFlow<KeyboardSettings> = settingsRepository.settings

    private val _uiState = MutableStateFlow(
        KeyboardUiState(language = settings.value.defaultLanguage)
    )
    val uiState: StateFlow<KeyboardUiState> = _uiState.asStateFlow()

    private var lastShiftTapTimeMs: Long = 0L
    private var pendingAutocorrectUndo: AutocorrectUndoState? = null

    fun onStartInput(editorInfo: EditorInfo?, ic: InputConnection?) {
        val action = (editorInfo?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        pendingAutocorrectUndo = null
        _uiState.update {
            it.copy(
                hanziComposing = "",
                hanziComposingDisplay = "",
                hanziCandidates = emptyList(),
                isSymbolMode = false,
                symbolPage = 0,
                imeAction = action,
            )
        }
        refreshContextBeforeCursor(ic)
    }

    fun onFinishInput(ic: InputConnection?) {
        pendingAutocorrectUndo = null
        commitComposingRaw(ic)
    }

    fun onSelectionChanged(ic: InputConnection?) {
        if (_uiState.value.hanziComposing.isEmpty()) {
            refreshContextBeforeCursor(ic)
        }
    }

    fun onDictionariesLoaded(ic: InputConnection?) {
        if (_uiState.value.hanziComposing.isNotEmpty()) {
            val candidates = dictionary.lookup(_uiState.value.hanziComposing)
            _uiState.update { it.copy(hanziCandidates = candidates) }
        }
        refreshContextBeforeCursor(ic)
    }

    fun switchLanguage(ic: InputConnection?) {
        pendingAutocorrectUndo = null
        commitComposingRaw(ic)
        _uiState.update { current ->
            current.copy(
                language = current.language.toggled(),
                isSymbolMode = false,
                symbolPage = 0,
                shiftState = ShiftState.OFF,
            )
        }
        refreshContextBeforeCursor(ic)
    }

    fun setLanguage(language: KeyboardLanguage, ic: InputConnection?) {
        if (_uiState.value.language == language) return
        pendingAutocorrectUndo = null
        commitComposingRaw(ic)
        _uiState.update { it.copy(language = language, isSymbolMode = false, symbolPage = 0) }
        refreshContextBeforeCursor(ic)
    }

    fun toggleHanziConversion(ic: InputConnection?) {
        val newEnabled = !settings.value.hanziConversionEnabled
        if (!newEnabled) {
            commitComposingRaw(ic)
        }
        settingsRepository.setHanziConversionEnabled(newEnabled)
        refreshContextBeforeCursor(ic)
    }

    fun onShiftTap() {
        val now = System.currentTimeMillis()
        _uiState.update { current ->
            val next = when (current.shiftState) {
                ShiftState.OFF -> ShiftState.ON
                ShiftState.ON -> if (now - lastShiftTapTimeMs < 350L) ShiftState.CAPS_LOCK else ShiftState.OFF
                ShiftState.CAPS_LOCK -> ShiftState.OFF
            }
            current.copy(shiftState = next)
        }
        lastShiftTapTimeMs = now
    }

    fun toggleSymbolMode() {
        _uiState.update { current ->
            current.copy(
                isSymbolMode = !current.isSymbolMode,
                symbolPage = 0,
            )
        }
    }

    fun toggleSymbolPage() {
        _uiState.update { current ->
            current.copy(symbolPage = if (current.symbolPage == 0) 1 else 0)
        }
    }

    fun onKeyInput(rawText: String, ic: InputConnection?) {
        if (ic == null || rawText.isEmpty()) return
        pendingAutocorrectUndo = null
        val current = _uiState.value
        val currentSettings = settings.value

        if (current.language == KeyboardLanguage.PINYIN) {
            if (currentSettings.toneInputMode.supportsNumberToTone &&
                rawText.length == 1 &&
                rawText[0] in '1'..'5'
            ) {
                val tone = rawText[0].digitToInt()
                if (currentSettings.hanziConversionEnabled && current.hanziComposing.isNotEmpty()) {
                    if (applyToneToComposing(tone, ic)) return
                } else {
                    if (applyToneBeforeCursor(tone, ic)) return
                }
            }

            if (currentSettings.hanziConversionEnabled &&
                !current.isSymbolMode &&
                rawText.all { PinyinToneEngine.isPinyinLetter(it) }
            ) {
                val lowerText = rawText.lowercase()
                val newComposing = current.hanziComposing + lowerText
                updateComposing(newComposing, ic)
                consumeSingleShift()
                return
            }

            if (current.hanziComposing.isNotEmpty()) {
                commitTopCandidateOrRaw(ic)
            }
        }

        ic.commitText(rawText, 1)
        consumeSingleShift()
        refreshContextBeforeCursor(ic)
    }

    fun onSpanishSuggestionSelected(chip: WordSuggestionChip, ic: InputConnection?) {
        if (ic == null || chip.text.isEmpty()) return
        pendingAutocorrectUndo = null
        val before = ic.getTextBeforeCursor(48, 0)?.toString().orEmpty()

        ic.beginBatchEdit()
        if (chip.isNextWord) {
            val needsLeadingSpace = before.isNotEmpty() && !before.last().isWhitespace()
            val prevWord = extractLastWordBefore(before)
            if (prevWord.isNotEmpty()) {
                nextWordPredictor.learnSpanishPair(prevWord, chip.text)
            }
            val toInsert = if (needsLeadingSpace) " ${chip.text} " else "${chip.text} "
            ic.commitText(toInsert, 1)
        } else {
            val currentWord = _uiState.value.spanishCurrentWord
            if (currentWord.isNotEmpty()) {
                val beforeCurrent = before.dropLast(currentWord.length)
                val prevWord = extractLastWordBefore(beforeCurrent)
                if (prevWord.isNotEmpty()) {
                    nextWordPredictor.learnSpanishPair(prevWord, chip.text)
                }
                ic.deleteSurroundingText(currentWord.length, 0)
            }
            ic.commitText("${chip.text} ", 1)
        }
        ic.endBatchEdit()

        consumeSingleShift()
        refreshContextBeforeCursor(ic)
    }

    fun onChineseNextWordSelected(word: String, ic: InputConnection?) {
        if (ic == null || word.isEmpty()) return
        pendingAutocorrectUndo = null
        val before = ic.getTextBeforeCursor(48, 0)?.toString().orEmpty()
        val isHanziMode = settings.value.hanziConversionEnabled

        if (isHanziMode) {
            val prevCjk = extractTrailingCjk(before)
            if (prevCjk.isNotEmpty()) {
                nextWordPredictor.learnHanziPair(prevCjk, word)
            }
            ic.commitText(word, 1)
        } else {
            val prevPinyin = extractLastPinyinToken(before)
            if (prevPinyin.isNotEmpty()) {
                nextWordPredictor.learnPinyinPair(prevPinyin, word)
            }
            val needsLeadingSpace = before.isNotEmpty() && !before.last().isWhitespace()
            val toInsert = if (needsLeadingSpace) " $word " else "$word "
            ic.commitText(toInsert, 1)
        }

        consumeSingleShift()
        refreshContextBeforeCursor(ic)
    }

    fun onToneMarkTap(tone: Int, ic: InputConnection?) {
        if (ic == null) return
        val current = _uiState.value
        val currentSettings = settings.value
        if (currentSettings.hanziConversionEnabled && current.hanziComposing.isNotEmpty()) {
            applyToneToComposing(tone, ic)
        } else {
            applyToneBeforeCursor(tone, ic)
        }
    }

    fun onToneVariantSelected(variant: String, ic: InputConnection?) {
        if (ic == null) return
        val current = _uiState.value
        val syllable = current.trailingSyllable
        if (syllable.isEmpty()) {
            ic.commitText(variant, 1)
            refreshContextBeforeCursor(ic)
            return
        }
        ic.beginBatchEdit()
        ic.deleteSurroundingText(syllable.length, 0)
        ic.commitText(variant, 1)
        ic.endBatchEdit()
        refreshContextBeforeCursor(ic)
    }

    fun onUmlautConvertTap(ic: InputConnection?) {
        if (ic == null) return
        val current = _uiState.value
        if (current.hanziComposing.isNotEmpty()) {
            val updated = current.hanziComposing.replace('v', 'ü')
            updateComposing(updated, ic)
            return
        }
        val syllable = current.trailingSyllable
        if (syllable.isEmpty()) {
            ic.commitText(if (current.isUppercase) "Ü" else "ü", 1)
            refreshContextBeforeCursor(ic)
            return
        }
        val replaced = syllable.replace('v', 'ü').replace('V', 'Ü').replace('u', 'ü').replace('U', 'Ü')
        if (replaced != syllable) {
            ic.beginBatchEdit()
            ic.deleteSurroundingText(syllable.length, 0)
            ic.commitText(replaced, 1)
            ic.endBatchEdit()
            refreshContextBeforeCursor(ic)
        }
    }

    fun onHanziCandidateSelected(candidate: HanziCandidate, ic: InputConnection?) {
        if (ic == null) return
        val composing = _uiState.value.hanziComposing
        val beforeFull = ic.getTextBeforeCursor(48, 0)?.toString().orEmpty()
        val displayLen = _uiState.value.hanziComposingDisplay.length
        val beforeComposing = if (displayLen <= beforeFull.length) {
            beforeFull.dropLast(displayLen)
        } else {
            beforeFull
        }
        val prevCjk = extractTrailingCjk(beforeComposing)
        if (prevCjk.isNotEmpty()) {
            nextWordPredictor.learnHanziPair(prevCjk, candidate.hanzi)
        }

        ic.beginBatchEdit()
        ic.commitText(candidate.hanzi, 1)
        val remaining = if (candidate.consumedInputLength in 1 until composing.length) {
            composing.substring(candidate.consumedInputLength)
        } else {
            ""
        }
        if (remaining.isNotEmpty()) {
            val display = formatComposingDisplay(remaining)
            ic.setComposingText(display, 1)
            ic.endBatchEdit()
            val candidates = dictionary.lookup(remaining)
            _uiState.update {
                it.copy(
                    hanziComposing = remaining,
                    hanziComposingDisplay = display,
                    hanziCandidates = candidates,
                    chineseNextSuggestions = emptyList(),
                )
            }
        } else {
            ic.endBatchEdit()
            _uiState.update {
                it.copy(
                    hanziComposing = "",
                    hanziComposingDisplay = "",
                    hanziCandidates = emptyList(),
                )
            }
            refreshContextBeforeCursor(ic)
        }
    }

    fun onSpaceTap(ic: InputConnection?) {
        if (ic == null) return
        val current = _uiState.value
        val currentSettings = settings.value

        // 1. Hanzi composing -> commit top candidate
        if (current.hanziComposing.isNotEmpty()) {
            val top = current.hanziCandidates.firstOrNull()
            if (top != null) {
                onHanziCandidateSelected(top, ic)
            } else {
                commitComposingRaw(ic)
                ic.commitText(" ", 1)
            }
            return
        }

        val before = ic.getTextBeforeCursor(48, 0)?.toString().orEmpty()

        // 2. Spanish Autocorrect on Space + bigram learning
        if (current.language == KeyboardLanguage.SPANISH && !current.isSymbolMode) {
            val word = SpanishAutocorrectEngine.extractTrailingSpanishWord(before)
            if (word.isNotEmpty()) {
                val prevWord = extractLastWordBefore(before.dropLast(word.length))
                if (currentSettings.spanishAutocorrectEnabled) {
                    val correction = current.spanishAutoCorrection?.takeIf { word == current.spanishCurrentWord }
                        ?: spanishAutocorrect.suggest(word).autoCorrection
                    if (correction != null && correction != word) {
                        val correctedWithSpace = "$correction "
                        ic.beginBatchEdit()
                        ic.deleteSurroundingText(word.length, 0)
                        ic.commitText(correctedWithSpace, 1)
                        ic.endBatchEdit()
                        if (prevWord.isNotEmpty()) {
                            nextWordPredictor.learnSpanishPair(prevWord, correction)
                        }
                        pendingAutocorrectUndo = AutocorrectUndoState(
                            originalWord = word,
                            correctedWithSpace = correctedWithSpace,
                        )
                        refreshContextBeforeCursor(ic)
                        return
                    }
                }
                if (prevWord.isNotEmpty()) {
                    nextWordPredictor.learnSpanishPair(prevWord, word)
                }
            }
        } else if (current.language == KeyboardLanguage.PINYIN && !currentSettings.hanziConversionEnabled) {
            // Learn Pinyin word pairs on Space
            val currentToken = extractLastPinyinToken(before)
            if (currentToken.isNotEmpty()) {
                val prevToken = extractLastPinyinToken(before.dropLast(currentToken.length))
                if (prevToken.isNotEmpty()) {
                    nextWordPredictor.learnPinyinPair(prevToken, currentToken)
                }
            }
        }

        pendingAutocorrectUndo = null
        ic.commitText(" ", 1)
        refreshContextBeforeCursor(ic)
    }

    fun onBackspace(ic: InputConnection?) {
        if (ic == null) return
        val current = _uiState.value

        if (current.hanziComposing.isNotEmpty()) {
            val shortened = current.hanziComposing.dropLast(1)
            if (shortened.isEmpty()) {
                ic.setComposingText("", 1)
                _uiState.update {
                    it.copy(
                        hanziComposing = "",
                        hanziComposingDisplay = "",
                        hanziCandidates = emptyList(),
                    )
                }
                refreshContextBeforeCursor(ic)
            } else {
                updateComposing(shortened, ic)
            }
            return
        }

        val undo = pendingAutocorrectUndo
        if (undo != null) {
            pendingAutocorrectUndo = null
            val before = ic.getTextBeforeCursor(undo.correctedWithSpace.length + 2, 0)?.toString().orEmpty()
            if (before.endsWith(undo.correctedWithSpace)) {
                ic.beginBatchEdit()
                ic.deleteSurroundingText(undo.correctedWithSpace.length, 0)
                ic.commitText(undo.originalWord, 1)
                ic.endBatchEdit()
                refreshContextBeforeCursor(ic)
                return
            }
        }

        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
        refreshContextBeforeCursor(ic)
    }

    fun onEnter(ic: InputConnection?) {
        if (ic == null) return
        pendingAutocorrectUndo = null
        val current = _uiState.value
        if (current.hanziComposing.isNotEmpty()) {
            commitComposingRaw(ic)
            return
        }
        val action = current.imeAction
        val handled = when (action) {
            EditorInfo.IME_ACTION_SEARCH,
            EditorInfo.IME_ACTION_GO,
            EditorInfo.IME_ACTION_SEND,
            EditorInfo.IME_ACTION_NEXT,
            EditorInfo.IME_ACTION_DONE -> ic.performEditorAction(action)
            else -> false
        }
        if (!handled) {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        }
        refreshContextBeforeCursor(ic)
    }

    private fun applyToneBeforeCursor(tone: Int, ic: InputConnection): Boolean {
        val before = ic.getTextBeforeCursor(24, 0)?.toString().orEmpty()
        val syllable = PinyinToneEngine.extractTrailingSyllable(before)
        if (syllable.isEmpty()) return false
        val converted = PinyinToneEngine.applyToneToSyllable(syllable, tone) ?: return false

        ic.beginBatchEdit()
        ic.deleteSurroundingText(syllable.length, 0)
        ic.commitText(converted, 1)
        ic.endBatchEdit()
        refreshContextBeforeCursor(ic)
        return true
    }

    private fun applyToneToComposing(tone: Int, ic: InputConnection): Boolean {
        val composing = _uiState.value.hanziComposing
        if (composing.isEmpty()) return false
        val syllable = PinyinToneEngine.extractTrailingSyllable(composing)
        if (syllable.isEmpty()) return false
        val converted = PinyinToneEngine.applyToneToSyllable(syllable, tone) ?: return false
        val updated = composing.dropLast(syllable.length) + converted
        updateComposing(updated, ic)
        return true
    }

    private fun updateComposing(newComposing: String, ic: InputConnection) {
        val display = formatComposingDisplay(newComposing)
        ic.setComposingText(display, 1)
        val candidates = dictionary.lookup(newComposing)
        _uiState.update {
            it.copy(
                hanziComposing = newComposing,
                hanziComposingDisplay = display,
                hanziCandidates = candidates,
                chineseNextSuggestions = emptyList(),
            )
        }
    }

    private fun commitTopCandidateOrRaw(ic: InputConnection) {
        val current = _uiState.value
        val top = current.hanziCandidates.firstOrNull()
        if (top != null) {
            ic.commitText(top.hanzi, 1)
        } else if (current.hanziComposing.isNotEmpty()) {
            ic.commitText(current.hanziComposing, 1)
        }
        _uiState.update {
            it.copy(
                hanziComposing = "",
                hanziComposingDisplay = "",
                hanziCandidates = emptyList(),
            )
        }
    }

    private fun commitComposingRaw(ic: InputConnection?) {
        val composing = _uiState.value.hanziComposing
        if (composing.isNotEmpty()) {
            ic?.commitText(composing, 1)
            _uiState.update {
                it.copy(
                    hanziComposing = "",
                    hanziComposingDisplay = "",
                    hanziCandidates = emptyList(),
                )
            }
        }
    }

    private fun formatComposingDisplay(composing: String): String {
        val hasTones = composing.any { PinyinToneEngine.extractToneNumber(it.toString()) in 1..4 }
        if (hasTones) return composing
        val segments = PinyinToneEngine.segmentPinyin(composing)
        return if (segments.size > 1) segments.joinToString("'") else composing
    }

    private fun refreshContextBeforeCursor(ic: InputConnection?) {
        val before = ic?.getTextBeforeCursor(48, 0)?.toString().orEmpty()
        val lang = _uiState.value.language
        val currentSettings = settings.value

        if (lang == KeyboardLanguage.SPANISH) {
            val word = SpanishAutocorrectEngine.extractTrailingSpanishWord(before)
            val chips = ArrayList<WordSuggestionChip>(6)
            var autoCorrection: String? = null

            if (word.isEmpty()) {
                // Cursor is after space / punctuation / start -> pure next-word predictions!
                if (currentSettings.nextWordPredictionsEnabled) {
                    nextWordPredictor.predictSpanishNext(before, maxResults = 6).forEach { next ->
                        chips.add(WordSuggestionChip(text = next, isAutocorrect = false, isNextWord = true))
                    }
                }
            } else {
                val acResult = if (currentSettings.spanishAutocorrectEnabled) {
                    spanishAutocorrect.suggest(word, maxSuggestions = 5)
                } else {
                    com.pinyin.keyboard.engine.SpanishSuggestionResult(emptyList(), null)
                }
                autoCorrection = acResult.autoCorrection
                val isValid = spanishAutocorrect.isValidWord(word)

                if (!isValid || autoCorrection != null) {
                    // Misspelled word: prioritize spelling autocorrections
                    acResult.suggestions.forEachIndexed { idx, s ->
                        chips.add(
                            WordSuggestionChip(
                                text = s,
                                isAutocorrect = idx == 0 && s == autoCorrection,
                                isNextWord = false,
                            )
                        )
                    }
                } else {
                    // Valid complete word (e.g. "como", "hola", "buenos"):
                    // 1) Include exact accent/ñ sibling first if one exists (e.g. "cómo" for "como")
                    val foldedWord = SpanishAutocorrectEngine.foldSpanish(word)
                    acResult.suggestions
                        .filter { SpanishAutocorrectEngine.foldSpanish(it) == foldedWord }
                        .take(1)
                        .forEach { sibling ->
                            chips.add(WordSuggestionChip(text = sibling, isAutocorrect = false, isNextWord = false))
                        }

                    // 2) Show next-word predictions right away (e.g. "estás", "te", "va", "siempre" after "como"!)
                    if (currentSettings.nextWordPredictionsEnabled) {
                        val nextWords = nextWordPredictor.predictSpanishNext("$word ", maxResults = 5)
                        for (nw in nextWords) {
                            if (chips.size >= 5) break
                            if (chips.none { it.text.equals(nw, ignoreCase = true) }) {
                                chips.add(WordSuggestionChip(text = nw, isAutocorrect = false, isNextWord = true))
                            }
                        }
                    }

                    // 3) Fill remaining slots with prefix completions
                    for (s in acResult.suggestions) {
                        if (chips.size >= 6) break
                        if (chips.none { it.text.equals(s, ignoreCase = true) }) {
                            chips.add(WordSuggestionChip(text = s, isAutocorrect = false, isNextWord = false))
                        }
                    }
                }
            }

            _uiState.update {
                it.copy(
                    trailingSyllable = "",
                    toneVariants = emptyList(),
                    chineseNextSuggestions = emptyList(),
                    spanishCurrentWord = word,
                    spanishSuggestions = chips,
                    spanishAutoCorrection = autoCorrection,
                )
            }
        } else {
            val syllable = PinyinToneEngine.extractTrailingSyllable(before)
            val variants = if (syllable.isNotEmpty()) PinyinToneEngine.allToneVariants(syllable) else emptyList()

            val chineseNext = if (currentSettings.nextWordPredictionsEnabled && _uiState.value.hanziComposing.isEmpty()) {
                if (currentSettings.hanziConversionEnabled) {
                    nextWordPredictor.predictHanziNext(before, maxResults = 8)
                } else {
                    if (syllable.isEmpty()) {
                        nextWordPredictor.predictPinyinNext(before, maxResults = 6)
                    } else if (!currentSettings.toneInputMode.supportsToneBar) {
                        val lookup = PinyinToneEngine.toLookupKey(syllable)
                        if (lookup in PinyinToneEngine.validSyllables || PinyinToneEngine.extractToneNumber(syllable) in 1..4) {
                            nextWordPredictor.predictPinyinNext("$before ", maxResults = 6)
                        } else {
                            emptyList()
                        }
                    } else {
                        emptyList()
                    }
                }
            } else {
                emptyList()
            }

            _uiState.update {
                it.copy(
                    trailingSyllable = syllable,
                    toneVariants = variants,
                    chineseNextSuggestions = chineseNext,
                    spanishCurrentWord = "",
                    spanishSuggestions = emptyList(),
                    spanishAutoCorrection = null,
                )
            }
        }
    }

    private fun extractLastWordBefore(text: String): String {
        val trimmed = text.trimEnd()
        if (trimmed.isEmpty()) return ""
        return SpanishAutocorrectEngine.extractTrailingSpanishWord(trimmed)
    }

    private fun extractLastPinyinToken(text: String): String {
        val trimmed = text.trimEnd()
        if (trimmed.isEmpty()) return ""
        var start = trimmed.length
        while (start > 0 && PinyinToneEngine.isPinyinLetter(trimmed[start - 1])) {
            start--
        }
        return trimmed.substring(start)
    }

    private fun extractTrailingCjk(text: String): String {
        val trimmed = text.trimEnd()
        if (trimmed.isEmpty()) return ""
        var start = trimmed.length
        while (start > 0 && NextWordPredictor.isCjkChar(trimmed[start - 1]) && trimmed.length - start < 3) {
            start--
        }
        return trimmed.substring(start)
    }

    private fun consumeSingleShift() {
        _uiState.update { current ->
            if (current.shiftState == ShiftState.ON) current.copy(shiftState = ShiftState.OFF) else current
        }
    }
}
