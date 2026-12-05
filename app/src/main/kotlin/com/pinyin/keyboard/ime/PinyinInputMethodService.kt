package com.pinyin.keyboard.ime

import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.util.Log
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.pinyin.keyboard.MainActivity
import com.pinyin.keyboard.engine.EnglishAutocorrectEngine
import com.pinyin.keyboard.engine.HanziDictionary
import com.pinyin.keyboard.engine.NextWordPredictor
import com.pinyin.keyboard.engine.OnlineTranslator
import com.pinyin.keyboard.engine.SpanishAutocorrectEngine
import com.pinyin.keyboard.settings.KeyboardSettingsRepository
import com.pinyin.keyboard.ui.theme.TecladoPinyinTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PinyinInputMethodService :
    InputMethodService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry

    private val store = ViewModelStore()
    override val viewModelStore: ViewModelStore get() = store

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var settingsRepository: KeyboardSettingsRepository
    private val dictionary = HanziDictionary()
    private val spanishAutocorrect = SpanishAutocorrectEngine()
    private val englishAutocorrect = EnglishAutocorrectEngine()
    private val nextWordPredictor = NextWordPredictor()
    private val onlineTranslator = OnlineTranslator()
    private lateinit var controller: PinyinImeController

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        settingsRepository = KeyboardSettingsRepository(this)
        controller = PinyinImeController(
            settingsRepository = settingsRepository,
            dictionary = dictionary,
            spanishAutocorrect = spanishAutocorrect,
            englishAutocorrect = englishAutocorrect,
            nextWordPredictor = nextWordPredictor,
            onlineTranslator = onlineTranslator,
            coroutineScope = serviceScope,
        )

        serviceScope.launch(Dispatchers.IO) {
            runCatching { nextWordPredictor.loadFromAssets(applicationContext) }
                .onFailure { Log.e("PinyinIME", "Failed to load next-word predictions", it) }
            withContext(Dispatchers.Main.immediate) {
                controller.onDictionariesLoaded(currentInputConnection)
            }
        }
        serviceScope.launch(Dispatchers.IO) {
            runCatching { englishAutocorrect.loadFromAssets(applicationContext) }
                .onFailure { Log.e("PinyinIME", "Failed to load English dictionary", it) }
            withContext(Dispatchers.Main.immediate) {
                controller.onDictionariesLoaded(currentInputConnection)
            }
        }
        serviceScope.launch(Dispatchers.IO) {
            runCatching { dictionary.loadFromAssets(applicationContext) }
                .onFailure { Log.e("PinyinIME", "Failed to load Chinese dictionary", it) }
            withContext(Dispatchers.Main.immediate) {
                controller.onDictionariesLoaded(currentInputConnection)
            }
        }
        serviceScope.launch(Dispatchers.IO) {
            runCatching { spanishAutocorrect.loadFromAssets(applicationContext) }
                .onFailure { Log.e("PinyinIME", "Failed to load Spanish dictionary", it) }
            withContext(Dispatchers.Main.immediate) {
                controller.onDictionariesLoaded(currentInputConnection)
            }
        }
    }

    override fun onCreateInputView(): View {
        window?.window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeViewModelStoreOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
        }

        return ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(this@PinyinInputMethodService)
            setViewTreeViewModelStoreOwner(this@PinyinInputMethodService)
            setViewTreeSavedStateRegistryOwner(this@PinyinInputMethodService)

            setContent {
                val uiState by controller.uiState.collectAsState()
                val settings by controller.settings.collectAsState()
                TecladoPinyinTheme {
                    PinyinKeyboardScreen(
                        uiState = uiState,
                        settings = settings,
                        onKeyInput = { controller.onKeyInput(it, currentInputConnection) },
                        onBackspace = { controller.onBackspace(currentInputConnection) },
                        onSpace = { controller.onSpaceTap(currentInputConnection) },
                        onEnter = { controller.onEnter(currentInputConnection) },
                        onShiftTap = { controller.onShiftTap() },
                        onToggleSymbols = { controller.toggleSymbolMode() },
                        onToggleSymbolPage = { controller.toggleSymbolPage() },
                        onSwitchLanguage = { forward -> controller.switchLanguage(currentInputConnection, forward) },
                        onShowSystemImePicker = { showSystemImePicker() },
                        onToggleHanzi = { controller.toggleHanziConversion(currentInputConnection) },
                        onToneMarkTap = { controller.onToneMarkTap(it, currentInputConnection) },
                        onToneVariantSelected = { controller.onToneVariantSelected(it, currentInputConnection) },
                        onUmlautTap = { controller.onUmlautConvertTap(currentInputConnection) },
                        onHanziSelected = { controller.onHanziCandidateSelected(it, currentInputConnection) },
                        onLatinSuggestionSelected = {
                            controller.onLatinSuggestionSelected(it, currentInputConnection)
                        },
                        onChineseNextWordSelected = {
                            controller.onChineseNextWordSelected(it, currentInputConnection)
                        },
                        onToggleTranslator = {
                            controller.toggleTranslator(currentInputConnection)
                        },
                        onCloseTranslator = {
                            controller.closeTranslator(currentInputConnection)
                        },
                        onOpenTranslatorPicker = { target ->
                            controller.openTranslatorLanguagePicker(target)
                        },
                        onCloseTranslatorPicker = {
                            controller.closeTranslatorLanguagePicker()
                        },
                        onSelectTranslatorLanguage = { code ->
                            controller.selectTranslatorLanguage(code)
                        },
                        onSwapTranslatorLanguages = {
                            controller.swapTranslatorLanguages()
                        },
                        onClearTranslatorInput = {
                            controller.clearTranslatorInput()
                        },
                        onInsertTranslation = { useRomanization ->
                            controller.insertTranslationToHost(currentInputConnection, useRomanization)
                        },
                        onOpenSettings = { openAppSettings() },
                    )
                }
            }
        }
    }

    override fun onWindowShown() {
        super.onWindowShown()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onWindowHidden() {
        super.onWindowHidden()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
    }

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)
        controller.onStartInput(editorInfo, currentInputConnection)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        controller.onFinishInput(currentInputConnection)
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int,
    ) {
        super.onUpdateSelection(
            oldSelStart,
            oldSelEnd,
            newSelStart,
            newSelEnd,
            candidatesStart,
            candidatesEnd,
        )
        controller.onSelectionChanged(currentInputConnection)
    }

    override fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        settingsRepository.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun showSystemImePicker() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showInputMethodPicker()
    }

    private fun openAppSettings() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    }
}
