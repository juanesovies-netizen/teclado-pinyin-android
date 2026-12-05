package com.pinyin.keyboard

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.pinyin.keyboard.settings.KeyboardSettingsRepository
import com.pinyin.keyboard.ui.main.SettingsScreen
import com.pinyin.keyboard.ui.theme.TecladoPinyinTheme

class MainActivity : ComponentActivity() {

    private lateinit var settingsRepository: KeyboardSettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settingsRepository = KeyboardSettingsRepository(this)

        enableEdgeToEdge()
        setContent {
            val settings by settingsRepository.settings.collectAsState()
            var isImeEnabled by remember { mutableStateOf(checkImeEnabled()) }
            var isImeSelected by remember { mutableStateOf(checkImeSelected()) }

            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                isImeEnabled = checkImeEnabled()
                isImeSelected = checkImeSelected()
            }

            TecladoPinyinTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    SettingsScreen(
                        settings = settings,
                        isImeEnabled = isImeEnabled,
                        isImeSelected = isImeSelected,
                        onOpenInputMethodSettings = {
                            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                        },
                        onShowInputMethodPicker = {
                            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                            imm?.showInputMethodPicker()
                        },
                        onRefreshImeStatus = {
                            isImeEnabled = checkImeEnabled()
                            isImeSelected = checkImeSelected()
                        },
                        onSelectToneMode = { settingsRepository.setToneInputMode(it) },
                        onToggleHanzi = { settingsRepository.setHanziConversionEnabled(it) },
                        onToggleSpanishAutocorrect = { settingsRepository.setSpanishAutocorrectEnabled(it) },
                        onToggleNextWordPredictions = { settingsRepository.setNextWordPredictionsEnabled(it) },
                        onToggleOnlineTranslator = { settingsRepository.setOnlineTranslatorEnabled(it) },
                        onToggleSpacebarSwipe = { settingsRepository.setSpacebarSwipeToSwitch(it) },
                        onToggleNumberRow = { settingsRepository.setShowNumberRow(it) },
                        onToggleHaptic = { settingsRepository.setHapticFeedback(it) },
                        onSelectDefaultLanguage = { settingsRepository.setDefaultLanguage(it) },
                        onSelectThemeMode = { settingsRepository.setThemeMode(it) },
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        settingsRepository.release()
        super.onDestroy()
    }

    private fun checkImeEnabled(): Boolean {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager ?: return false
        return imm.enabledInputMethodList.any { it.packageName == packageName }
    }

    private fun checkImeSelected(): Boolean {
        val defaultIme = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        return defaultIme?.startsWith("$packageName/") == true
    }
}
