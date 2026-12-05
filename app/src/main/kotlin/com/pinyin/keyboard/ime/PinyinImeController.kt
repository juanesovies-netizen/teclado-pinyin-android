package com.pinyin.keyboard.ime

import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import com.pinyin.keyboard.engine.EnglishAutocorrectEngine
import com.pinyin.keyboard.engine.HanziCandidate
import com.pinyin.keyboard.engine.HanziDictionary
import com.pinyin.keyboard.engine.NextWordPredictor
import com.pinyin.keyboard.engine.OnlineTranslator
import com.pinyin.keyboard.engine.PinyinToneEngine
import com.pinyin.keyboard.engine.SpanishAutocorrectEngine
import com.pinyin.keyboard.engine.TranslationLanguages
import com.pinyin.keyboard.settings.KeyboardLanguage
import com.pinyin.keyboard.settings.KeyboardSettings
import com.pinyin.keyboard.settings.KeyboardSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ShiftState {
    OFF,
    ON,
    CAPS_LOCK,
}

data class WordSuggestionChip(
    val text: String,
    val isAutocorrect: Boolean = false,
    val isNextWord: Boolean = false,
    val isVerbatim: Boolean = false,
)

data class LatinSuggestionSlots(
    val left: WordSuggestionChip? = null,
    val center: WordSuggestionChip? = null,
    val right: WordSuggestionChip? = null,
) {
    val hasAny: Boolean
        get() = left != null || center != null || right != null
}

private data class AutocorrectUndoState(
    val originalWord: String,
    val correctedWithSpace: String,
)

enum class TranslatorPickerTarget {
    NONE,
    SOURCE,
    TARGET,
}

data class TranslatorUiState(
    val isActive: Boolean = false,
    val sourceLangCode: String = "auto",
    val targetLangCode: String = "zh-CN",
    val inputText: String = "",
    val translatedText: String = "",
    val romanization: String? = null,
    val detectedSourceCode: String? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val pickerTarget: TranslatorPickerTarget = TranslatorPickerTarget.NONE,
    val pickerQuery: String = "",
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
    val latinCurrentWord: String = "",
    val latinSuggestions: LatinSuggestionSlots = LatinSuggestionSlots(),
    val latinAutoCorrection: String? = null,
    val translator: TranslatorUiState = TranslatorUiState(),
    val imeAction: Int = EditorInfo.IME_ACTION_UNSPECIFIED,
) {
    val isUppercase: Boolean
        get() = shiftState != ShiftState.OFF
}

class PinyinImeController(
    private val settingsRepository: KeyboardSettingsRepository,
    private val dictionary: HanziDictionary,
    private val spanishAutocorrect: SpanishAutocorrectEngine,
    private val englishAutocorrect: EnglishAutocorrectEngine,
    private val nextWordPredictor: NextWordPredictor,
    private val onlineTranslator: OnlineTranslator,
    private val coroutineScope: CoroutineScope,
) {
    val settings: StateFlow<KeyboardSettings> = settingsRepository.settings

    private val _uiState = MutableStateFlow(
        KeyboardUiState(
            language = settings.value.defaultLanguage,
            translator = TranslatorUiState(
                sourceLangCode = settings.value.translatorSourceLang,
                targetLangCode = settings.value.translatorTargetLang,
            ),
        )
    )
    val uiState: StateFlow<KeyboardUiState> = _uiState.asStateFlow()

    private var lastShiftTapTimeMs: Long = 0L
    private var pendingAutocorrectUndo: AutocorrectUndoState? = null
    private var translateJob: Job? = null

    private val translatorBufferIc = TranslatorBufferInputConnection { text ->
        if (!_uiState.value.translator.isActive) return@TranslatorBufferInputConnection
        _uiState.update { state ->
            state.copy(
                translator = state.translator.copy(
                    inputText = text,
                    errorMessage = null,
                )
            )
        }
        scheduleLiveTranslation(text)
    }

    private fun activeIc(hostIc: InputConnection?): InputConnection? =
        if (_uiState.value.translator.isActive) translatorBufferIc else hostIc

    fun onStartInput(editorInfo: EditorInfo?, ic: InputConnection?) {
        val action = (editorInfo?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        pendingAutocorrectUndo = null
        translateJob?.cancel()
        _uiState.update {
            it.copy(
                hanziComposing = "",
                hanziComposingDisplay = "",
                hanziCandidates = emptyList(),
                isSymbolMode = false,
                symbolPage = 0,
                translator = TranslatorUiState(
                    isActive = false,
                    sourceLangCode = settings.value.translatorSourceLang,
                    targetLangCode = settings.value.translatorTargetLang,
                ),
                imeAction = action,
            )
        }
        translatorBufferIc.clear()
        refreshContextBeforeCursor(ic)
    }

    fun onFinishInput(ic: InputConnection?) {
        pendingAutocorrectUndo = null
        translateJob?.cancel()
        commitComposingRaw(activeIc(ic))
    }

    fun onSelectionChanged(ic: InputConnection?) {
        if (_uiState.value.translator.isActive) return
        if (_uiState.value.hanziComposing.isEmpty()) {
            refreshContextBeforeCursor(ic)
        }
    }

    fun onDictionariesLoaded(ic: InputConnection?) {
        if (_uiState.value.hanziComposing.isNotEmpty()) {
            val candidates = dictionary.lookup(_uiState.value.hanziComposing)
            _uiState.update { it.copy(hanziCandidates = candidates) }
        }
        refreshContextBeforeCursor(activeIc(ic))
    }

    fun switchLanguage(ic: InputConnection?, forward: Boolean = true) {
        val targetIc = activeIc(ic)
        pendingAutocorrectUndo = null
        commitComposingRaw(targetIc)
        _uiState.update { current ->
            current.copy(
                language = if (forward) current.language.next() else current.language.previous(),
                isSymbolMode = false,
                symbolPage = 0,
                shiftState = ShiftState.OFF,
            )
        }
        refreshContextBeforeCursor(targetIc)
    }

    fun setLanguage(language: KeyboardLanguage, ic: InputConnection?) {
        if (_uiState.value.language == language) return
        val targetIc = activeIc(ic)
        pendingAutocorrectUndo = null
        commitComposingRaw(targetIc)
        _uiState.update { it.copy(language = language, isSymbolMode = false, symbolPage = 0) }
        refreshContextBeforeCursor(targetIc)
    }

    fun toggleHanziConversion(ic: InputConnection?) {
        val targetIc = activeIc(ic)
        val newEnabled = !settings.value.hanziConversionEnabled
        if (!newEnabled) {
            commitComposingRaw(targetIc)
        }
        settingsRepository.setHanziConversionEnabled(newEnabled)
        refreshContextBeforeCursor(targetIc)
    }

    // ---- Online Translator Controls ----

    fun toggleTranslator(hostIc: InputConnection?) {
        if (_uiState.value.translator.isActive) {
            closeTranslator(hostIc)
        } else {
            pendingAutocorrectUndo = null
            commitComposingRaw(hostIc)
            val selected = hostIc?.getSelectedText(0)?.toString()?.trim().orEmpty()
            val currentSettings = settings.value
            _uiState.update {
                it.copy(
                    isSymbolMode = false,
                    symbolPage = 0,
                    translator = TranslatorUiState(
                        isActive = true,
                        sourceLangCode = currentSettings.translatorSourceLang,
                        targetLangCode = currentSettings.translatorTargetLang,
                    ),
                )
            }
            if (selected.isNotEmpty()) {
                translatorBufferIc.setText(selected)
            } else {
                translatorBufferIc.clear()
            }
            refreshContextBeforeCursor(translatorBufferIc)
        }
    }

    fun closeTranslator(hostIc: InputConnection?) {
        translateJob?.cancel()
        pendingAutocorrectUndo = null
        _uiState.update {
            it.copy(
                hanziComposing = "",
                hanziComposingDisplay = "",
                hanziCandidates = emptyList(),
                translator = it.translator.copy(
                    isActive = false,
                    inputText = "",
                    translatedText = "",
                    romanization = null,
                    detectedSourceCode = null,
                    isLoading = false,
                    errorMessage = null,
                    pickerTarget = TranslatorPickerTarget.NONE,
                    pickerQuery = "",
                ),
            )
        }
        translatorBufferIc.clear()
        refreshContextBeforeCursor(hostIc)
    }

    fun openTranslatorLanguagePicker(target: TranslatorPickerTarget) {
        _uiState.update {
            it.copy(
                isSymbolMode = false,
                symbolPage = 0,
                translator = it.translator.copy(
                    pickerTarget = target,
                    pickerQuery = "",
                ),
            )
        }
    }

    fun closeTranslatorLanguagePicker() {
        _uiState.update {
            it.copy(
                translator = it.translator.copy(
                    pickerTarget = TranslatorPickerTarget.NONE,
                    pickerQuery = "",
                ),
            )
        }
    }

    fun selectTranslatorLanguage(code: String) {
        val current = _uiState.value.translator
        val target = current.pickerTarget
        if (target == TranslatorPickerTarget.NONE) return

        var newSource = current.sourceLangCode
        var newTarget = current.targetLangCode

        if (target == TranslatorPickerTarget.SOURCE) {
            if (code != "auto" && code.equals(newTarget, ignoreCase = true)) {
                newTarget = if (current.sourceLangCode == "auto") {
                    current.detectedSourceCode?.takeIf { !it.equals(code, ignoreCase = true) }
                        ?: if (code.equals("es", ignoreCase = true)) "zh-CN" else "es"
                } else {
                    current.sourceLangCode
                }
            }
            newSource = code
        } else {
            if (code.equals(newSource, ignoreCase = true)) {
                newSource = current.targetLangCode
            }
            newTarget = code
        }

        settingsRepository.setTranslatorLanguages(newSource, newTarget)
        _uiState.update {
            it.copy(
                translator = it.translator.copy(
                    sourceLangCode = newSource,
                    targetLangCode = newTarget,
                    detectedSourceCode = null,
                    errorMessage = null,
                    pickerTarget = TranslatorPickerTarget.NONE,
                    pickerQuery = "",
                ),
            )
        }
        val text = _uiState.value.translator.inputText
        if (text.isNotBlank()) {
            scheduleLiveTranslation(text, immediate = true)
        }
    }

    fun swapTranslatorLanguages() {
        val current = _uiState.value.translator
        val newSource = current.targetLangCode
        val newTarget = if (current.sourceLangCode == "auto") {
            current.detectedSourceCode?.takeIf { !it.equals(newSource, ignoreCase = true) }
                ?: if (newSource.equals("es", ignoreCase = true)) "zh-CN" else "es"
        } else {
            current.sourceLangCode
        }

        val previousTranslated = current.translatedText
        settingsRepository.setTranslatorLanguages(newSource, newTarget)
        _uiState.update {
            it.copy(
                translator = it.translator.copy(
                    sourceLangCode = newSource,
                    targetLangCode = newTarget,
                    detectedSourceCode = null,
                    errorMessage = null,
                    pickerTarget = TranslatorPickerTarget.NONE,
                    pickerQuery = "",
                ),
            )
        }
        if (previousTranslated.isNotBlank()) {
            translatorBufferIc.setText(previousTranslated)
            refreshContextBeforeCursor(translatorBufferIc)
        } else if (current.inputText.isNotBlank()) {
            scheduleLiveTranslation(current.inputText, immediate = true)
        }
    }

    fun clearTranslatorInput() {
        translateJob?.cancel()
        pendingAutocorrectUndo = null
        _uiState.update {
            it.copy(
                hanziComposing = "",
                hanziComposingDisplay = "",
                hanziCandidates = emptyList(),
                translator = it.translator.copy(
                    inputText = "",
                    translatedText = "",
                    romanization = null,
                    detectedSourceCode = null,
                    isLoading = false,
                    errorMessage = null,
                ),
            )
        }
        translatorBufferIc.clear()
        refreshContextBeforeCursor(translatorBufferIc)
    }

    fun insertTranslationToHost(hostIc: InputConnection?, useRomanization: Boolean = false) {
        val current = _uiState.value.translator
        val textToInsert = if (useRomanization && !current.romanization.isNullOrBlank()) {
            current.romanization
        } else {
            current.translatedText
        }
        if (textToInsert.isBlank()) return
        hostIc?.commitText(textToInsert, 1)
        clearTranslatorInput()
    }

    private fun scheduleLiveTranslation(text: String, immediate: Boolean = false) {
        translateJob?.cancel()
        if (!_uiState.value.translator.isActive) return
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            _uiState.update {
                it.copy(
                    translator = it.translator.copy(
                        translatedText = "",
                        romanization = null,
                        detectedSourceCode = null,
                        isLoading = false,
                        errorMessage = null,
                    ),
                )
            }
            return
        }

        translateJob = coroutineScope.launch {
            if (!immediate) {
                delay(420L)
            }
            val snapshot = _uiState.value.translator
            if (!snapshot.isActive) return@launch
            _uiState.update {
                it.copy(
                    translator = it.translator.copy(
                        isLoading = true,
                        errorMessage = null,
                    ),
                )
            }
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    onlineTranslator.translate(trimmed, snapshot.sourceLangCode, snapshot.targetLangCode)
                }
            }
            if (!_uiState.value.translator.isActive) return@launch
            result.onSuccess { res ->
                _uiState.update {
                    it.copy(
                        translator = it.translator.copy(
                            translatedText = res.translatedText,
                            romanization = res.romanization,
                            detectedSourceCode = res.detectedSourceCode,
                            isLoading = false,
                            errorMessage = null,
                        ),
                    )
                }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        translator = it.translator.copy(
                            isLoading = false,
                            errorMessage = "Sin conexión o error al traducir",
                        ),
                    )
                }
            }
        }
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

    fun onKeyInput(rawText: String, hostIc: InputConnection?) {
        if (rawText.isEmpty()) return
        val current = _uiState.value
        if (current.translator.isActive && current.translator.pickerTarget != TranslatorPickerTarget.NONE) {
            _uiState.update {
                it.copy(
                    translator = it.translator.copy(
                        pickerQuery = it.translator.pickerQuery + rawText,
                    ),
                )
            }
            consumeSingleShift()
            return
        }
        val ic = activeIc(hostIc) ?: return
        pendingAutocorrectUndo = null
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

    fun onLatinSuggestionSelected(chip: WordSuggestionChip, hostIc: InputConnection?) {
        val ic = activeIc(hostIc) ?: return
        if (chip.text.isEmpty()) return
        pendingAutocorrectUndo = null
        val lang = _uiState.value.language
        val before = ic.getTextBeforeCursor(48, 0)?.toString().orEmpty()

        ic.beginBatchEdit()
        if (chip.isVerbatim) {
            // User explicitly chose to keep their exact word without autocorrect!
            val currentWord = _uiState.value.latinCurrentWord
            val beforeCurrent = if (currentWord.isNotEmpty() && before.length >= currentWord.length) {
                before.dropLast(currentWord.length)
            } else {
                before
            }
            val prevWord = extractLastLatinWordBefore(beforeCurrent, lang)
            if (lang == KeyboardLanguage.SPANISH) {
                spanishAutocorrect.learnWord(chip.text)
                if (prevWord.isNotEmpty()) nextWordPredictor.learnSpanishPair(prevWord, chip.text)
            } else if (lang == KeyboardLanguage.ENGLISH) {
                englishAutocorrect.learnWord(chip.text)
                if (prevWord.isNotEmpty()) nextWordPredictor.learnEnglishPair(prevWord, chip.text)
            }
            // Keep the word as already typed and simply add a trailing space
            ic.commitText(" ", 1)
        } else if (chip.isNextWord) {
            val needsLeadingSpace = before.isNotEmpty() && !before.last().isWhitespace()
            val prevWord = extractLastLatinWordBefore(before, lang)
            if (prevWord.isNotEmpty()) {
                if (lang == KeyboardLanguage.SPANISH) {
                    nextWordPredictor.learnSpanishPair(prevWord, chip.text)
                } else if (lang == KeyboardLanguage.ENGLISH) {
                    nextWordPredictor.learnEnglishPair(prevWord, chip.text)
                }
            }
            val toInsert = if (needsLeadingSpace) " ${chip.text} " else "${chip.text} "
            ic.commitText(toInsert, 1)
        } else {
            val currentWord = _uiState.value.latinCurrentWord
            if (currentWord.isNotEmpty()) {
                val beforeCurrent = before.dropLast(currentWord.length)
                val prevWord = extractLastLatinWordBefore(beforeCurrent, lang)
                if (prevWord.isNotEmpty()) {
                    if (lang == KeyboardLanguage.SPANISH) {
                        nextWordPredictor.learnSpanishPair(prevWord, chip.text)
                    } else if (lang == KeyboardLanguage.ENGLISH) {
                        nextWordPredictor.learnEnglishPair(prevWord, chip.text)
                    }
                }
                ic.deleteSurroundingText(currentWord.length, 0)
            }
            ic.commitText("${chip.text} ", 1)
        }
        ic.endBatchEdit()

        consumeSingleShift()
        refreshContextBeforeCursor(ic)
    }

    fun onChineseNextWordSelected(word: String, hostIc: InputConnection?) {
        val ic = activeIc(hostIc) ?: return
        if (word.isEmpty()) return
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

    fun onToneMarkTap(tone: Int, hostIc: InputConnection?) {
        val ic = activeIc(hostIc) ?: return
        val current = _uiState.value
        val currentSettings = settings.value
        if (currentSettings.hanziConversionEnabled && current.hanziComposing.isNotEmpty()) {
            applyToneToComposing(tone, ic)
        } else {
            applyToneBeforeCursor(tone, ic)
        }
    }

    fun onToneVariantSelected(variant: String, hostIc: InputConnection?) {
        val ic = activeIc(hostIc) ?: return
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

    fun onUmlautConvertTap(hostIc: InputConnection?) {
        val ic = activeIc(hostIc) ?: return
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

    fun onHanziCandidateSelected(candidate: HanziCandidate, hostIc: InputConnection?) {
        val ic = activeIc(hostIc) ?: return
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

    fun onSpaceTap(hostIc: InputConnection?) {
        val current = _uiState.value
        if (current.translator.isActive && current.translator.pickerTarget != TranslatorPickerTarget.NONE) {
            _uiState.update {
                it.copy(translator = it.translator.copy(pickerQuery = it.translator.pickerQuery + " "))
            }
            return
        }
        val ic = activeIc(hostIc) ?: return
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

        // 2. Spanish & English Autocorrect on Space + bigram learning
        if ((current.language == KeyboardLanguage.SPANISH || current.language == KeyboardLanguage.ENGLISH) &&
            !current.isSymbolMode
        ) {
            val word = extractTrailingLatinWord(before, current.language)
            if (word.isNotEmpty()) {
                val prevWord = extractLastLatinWordBefore(before.dropLast(word.length), current.language)
                if (currentSettings.spanishAutocorrectEnabled) {
                    val correction = current.latinAutoCorrection?.takeIf { word == current.latinCurrentWord }
                        ?: if (current.language == KeyboardLanguage.SPANISH) {
                            spanishAutocorrect.suggest(word).autoCorrection
                        } else {
                            englishAutocorrect.suggest(word).autoCorrection
                        }
                    if (correction != null && correction != word) {
                        val correctedWithSpace = "$correction "
                        ic.beginBatchEdit()
                        ic.deleteSurroundingText(word.length, 0)
                        ic.commitText(correctedWithSpace, 1)
                        ic.endBatchEdit()
                        if (prevWord.isNotEmpty()) {
                            if (current.language == KeyboardLanguage.SPANISH) {
                                nextWordPredictor.learnSpanishPair(prevWord, correction)
                            } else {
                                nextWordPredictor.learnEnglishPair(prevWord, correction)
                            }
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
                    if (current.language == KeyboardLanguage.SPANISH) {
                        nextWordPredictor.learnSpanishPair(prevWord, word)
                    } else {
                        nextWordPredictor.learnEnglishPair(prevWord, word)
                    }
                }
            }
        } else if (current.language == KeyboardLanguage.PINYIN && !currentSettings.hanziConversionEnabled) {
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

    fun onBackspace(hostIc: InputConnection?) {
        val current = _uiState.value
        if (current.translator.isActive && current.translator.pickerTarget != TranslatorPickerTarget.NONE) {
            _uiState.update {
                it.copy(translator = it.translator.copy(pickerQuery = it.translator.pickerQuery.dropLast(1)))
            }
            return
        }
        val ic = activeIc(hostIc) ?: return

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

    fun onEnter(hostIc: InputConnection?) {
        pendingAutocorrectUndo = null
        val current = _uiState.value
        if (current.translator.isActive) {
            if (current.translator.pickerTarget != TranslatorPickerTarget.NONE) {
                val firstMatch = TranslationLanguages.search(
                    query = current.translator.pickerQuery,
                    includeAuto = current.translator.pickerTarget == TranslatorPickerTarget.SOURCE,
                ).firstOrNull()
                if (firstMatch != null) {
                    selectTranslatorLanguage(firstMatch.code)
                } else {
                    closeTranslatorLanguagePicker()
                }
                return
            }
            if (current.hanziComposing.isNotEmpty()) {
                commitComposingRaw(translatorBufferIc)
                return
            }
            if (current.translator.translatedText.isNotBlank()) {
                insertTranslationToHost(hostIc, useRomanization = false)
            } else if (current.translator.inputText.isNotBlank()) {
                scheduleLiveTranslation(current.translator.inputText, immediate = true)
            }
            return
        }
        val ic = hostIc ?: return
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

        if (lang == KeyboardLanguage.SPANISH || lang == KeyboardLanguage.ENGLISH) {
            val isSpanish = lang == KeyboardLanguage.SPANISH
            val word = extractTrailingLatinWord(before, lang)
            var slots = LatinSuggestionSlots()
            var autoCorrection: String? = null

            if (word.isEmpty()) {
                // After space / sentence start: 3 next-word predictions -> Left (#2) | Center (#1) | Right (#3)
                if (currentSettings.nextWordPredictionsEnabled) {
                    val preds = if (isSpanish) {
                        nextWordPredictor.predictSpanishNext(before, maxResults = 3)
                    } else {
                        nextWordPredictor.predictEnglishNext(before, maxResults = 3)
                    }
                    slots = LatinSuggestionSlots(
                        left = preds.getOrNull(1)?.let { WordSuggestionChip(text = it, isNextWord = true) },
                        center = preds.getOrNull(0)?.let { WordSuggestionChip(text = it, isNextWord = true) },
                        right = preds.getOrNull(2)?.let { WordSuggestionChip(text = it, isNextWord = true) },
                    )
                }
            } else {
                val suggestionsList: List<String>
                val isValid: Boolean
                if (isSpanish) {
                    isValid = spanishAutocorrect.isValidWord(word)
                    val res = if (currentSettings.spanishAutocorrectEnabled) {
                        spanishAutocorrect.suggest(word, maxSuggestions = 5)
                    } else {
                        com.pinyin.keyboard.engine.SpanishSuggestionResult(emptyList(), null)
                    }
                    autoCorrection = res.autoCorrection
                    suggestionsList = res.suggestions
                } else {
                    isValid = englishAutocorrect.isValidWord(word)
                    val res = if (currentSettings.spanishAutocorrectEnabled) {
                        englishAutocorrect.suggest(word, maxSuggestions = 5)
                    } else {
                        com.pinyin.keyboard.engine.EnglishSuggestionResult(emptyList(), null)
                    }
                    autoCorrection = res.autoCorrection
                    suggestionsList = res.suggestions
                }

                if (!isValid || autoCorrection != null) {
                    // Misspelled / unknown word:
                    // Left = exact word as typed (verbatim, keep without autocorrect)
                    // Center = autocorrection applied on Space (or top suggestion)
                    // Right = another word suggestion
                    val leftChip = WordSuggestionChip(text = word, isVerbatim = true)
                    val centerWord = autoCorrection ?: suggestionsList.firstOrNull { !it.equals(word, ignoreCase = false) }
                    val centerChip = centerWord?.let {
                        WordSuggestionChip(text = it, isAutocorrect = (it == autoCorrection))
                    }
                    val rightWord = suggestionsList.firstOrNull {
                        it != word && it != centerWord
                    }
                    val rightChip = rightWord?.let { WordSuggestionChip(text = it) }
                    slots = LatinSuggestionSlots(
                        left = leftChip,
                        center = centerChip,
                        right = rightChip,
                    )
                } else {
                    // Correctly spelled word:
                    // Center = the valid word itself
                    // Left & Right = two word suggestions (accent/contraction sibling, next-word, or completions)
                    val sideChips = ArrayList<WordSuggestionChip>(2)

                    val foldedWord = if (isSpanish) {
                        SpanishAutocorrectEngine.foldSpanish(word)
                    } else {
                        EnglishAutocorrectEngine.foldEnglish(word)
                    }
                    // 1) Exact accent/contraction sibling (e.g., "cómo" for "como")
                    suggestionsList
                        .firstOrNull { cand ->
                            val cf = if (isSpanish) {
                                SpanishAutocorrectEngine.foldSpanish(cand)
                            } else {
                                EnglishAutocorrectEngine.foldEnglish(cand)
                            }
                            cf == foldedWord && cand != word
                        }
                        ?.let { sibling ->
                            sideChips.add(WordSuggestionChip(text = sibling, isNextWord = false))
                        }

                    // 2) Next-word predictions (e.g., "estás", "te" for "como")
                    if (currentSettings.nextWordPredictionsEnabled && sideChips.size < 2) {
                        val nextWords = if (isSpanish) {
                            nextWordPredictor.predictSpanishNext("$word ", maxResults = 3)
                        } else {
                            nextWordPredictor.predictEnglishNext("$word ", maxResults = 3)
                        }
                        for (nw in nextWords) {
                            if (sideChips.size >= 2) break
                            if (!nw.equals(word, ignoreCase = true) &&
                                sideChips.none { it.text.equals(nw, ignoreCase = true) }
                            ) {
                                sideChips.add(WordSuggestionChip(text = nw, isNextWord = true))
                            }
                        }
                    }

                    // 3) Fallback to prefix completions if still < 2 side suggestions
                    if (sideChips.size < 2) {
                        for (s in suggestionsList) {
                            if (sideChips.size >= 2) break
                            if (!s.equals(word, ignoreCase = true) &&
                                sideChips.none { it.text.equals(s, ignoreCase = true) }
                            ) {
                                sideChips.add(WordSuggestionChip(text = s, isNextWord = false))
                            }
                        }
                    }

                    slots = LatinSuggestionSlots(
                        left = sideChips.getOrNull(0),
                        center = WordSuggestionChip(text = word, isVerbatim = true),
                        right = sideChips.getOrNull(1),
                    )
                }
            }

            _uiState.update {
                it.copy(
                    trailingSyllable = "",
                    toneVariants = emptyList(),
                    chineseNextSuggestions = emptyList(),
                    latinCurrentWord = word,
                    latinSuggestions = slots,
                    latinAutoCorrection = autoCorrection,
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
                    latinCurrentWord = "",
                    latinSuggestions = LatinSuggestionSlots(),
                    latinAutoCorrection = null,
                )
            }
        }
    }

    private fun extractTrailingLatinWord(text: String, lang: KeyboardLanguage): String =
        if (lang == KeyboardLanguage.ENGLISH) {
            EnglishAutocorrectEngine.extractTrailingEnglishWord(text)
        } else {
            SpanishAutocorrectEngine.extractTrailingSpanishWord(text)
        }

    private fun extractLastLatinWordBefore(text: String, lang: KeyboardLanguage): String {
        val trimmed = text.trimEnd()
        if (trimmed.isEmpty()) return ""
        return extractTrailingLatinWord(trimmed, lang)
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
