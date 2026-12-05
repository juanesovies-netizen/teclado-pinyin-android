package com.pinyin.keyboard.settings

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ToneInputMode(val prefValue: String) {
    LONG_PRESS("long_press"),
    NUMBER_TO_TONE("number_to_tone"),
    TONE_BAR("tone_bar"),
    COMBINED("combined");

    val supportsLongPress: Boolean
        get() = this == LONG_PRESS || this == COMBINED

    val supportsNumberToTone: Boolean
        get() = this == NUMBER_TO_TONE || this == COMBINED

    val supportsToneBar: Boolean
        get() = this == TONE_BAR || this == COMBINED

    companion object {
        fun fromPref(value: String?): ToneInputMode =
            entries.firstOrNull { it.prefValue == value } ?: LONG_PRESS
    }
}

enum class KeyboardLanguage(val prefValue: String, val shortLabel: String, val displayLabel: String) {
    SPANISH("es", "ES", "Español"),
    ENGLISH("en", "EN", "Inglés"),
    PINYIN("zh_pinyin", "PY", "Pinyin");

    fun next(): KeyboardLanguage = when (this) {
        PINYIN -> SPANISH
        SPANISH -> ENGLISH
        ENGLISH -> PINYIN
    }

    fun previous(): KeyboardLanguage = when (this) {
        PINYIN -> ENGLISH
        ENGLISH -> SPANISH
        SPANISH -> PINYIN
    }

    fun toggled(): KeyboardLanguage = next()

    companion object {
        fun fromPref(value: String?): KeyboardLanguage =
            entries.firstOrNull { it.prefValue == value } ?: PINYIN
    }
}

enum class KeyboardThemeMode(val prefValue: String, val displayLabel: String) {
    OLED_BLACK("oled_black", "Negro puro"),
    DARK("dark", "Oscuro"),
    LIGHT("light", "Claro");

    companion object {
        fun fromPref(value: String?): KeyboardThemeMode =
            entries.firstOrNull { it.prefValue == value } ?: OLED_BLACK
    }
}

data class KeyboardSettings(
    val toneInputMode: ToneInputMode = ToneInputMode.LONG_PRESS,
    val hanziConversionEnabled: Boolean = false,
    val spanishAutocorrectEnabled: Boolean = true,
    val nextWordPredictionsEnabled: Boolean = true,
    val onlineTranslatorEnabled: Boolean = true,
    val translatorSourceLang: String = "auto",
    val translatorTargetLang: String = "zh-CN",
    val spacebarSwipeToSwitch: Boolean = true,
    val showNumberRow: Boolean = true,
    val hapticFeedback: Boolean = true,
    val defaultLanguage: KeyboardLanguage = KeyboardLanguage.PINYIN,
    val themeMode: KeyboardThemeMode = KeyboardThemeMode.OLED_BLACK,
)

class KeyboardSettingsRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<KeyboardSettings> = _settings.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _settings.value = readSettings()
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun release() {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    fun setToneInputMode(mode: ToneInputMode) {
        prefs.edit().apply {
            putString(KEY_TONE_MODE, mode.prefValue)
            if (mode == ToneInputMode.NUMBER_TO_TONE) {
                putBoolean(KEY_SHOW_NUMBER_ROW, true)
            }
            apply()
        }
    }

    fun setHanziConversionEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HANZI_ENABLED, enabled).apply()
    }

    fun setSpanishAutocorrectEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SPANISH_AUTOCORRECT, enabled).apply()
    }

    fun setNextWordPredictionsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NEXT_WORD_PREDICTIONS, enabled).apply()
    }

    fun setOnlineTranslatorEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ONLINE_TRANSLATOR, enabled).apply()
    }

    fun setTranslatorLanguages(sourceCode: String, targetCode: String) {
        prefs.edit()
            .putString(KEY_TRANSLATOR_SOURCE, sourceCode)
            .putString(KEY_TRANSLATOR_TARGET, targetCode)
            .apply()
    }

    fun setSpacebarSwipeToSwitch(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SPACEBAR_SWIPE, enabled).apply()
    }

    fun setShowNumberRow(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_NUMBER_ROW, enabled).apply()
    }

    fun setHapticFeedback(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTIC_FEEDBACK, enabled).apply()
    }

    fun setDefaultLanguage(language: KeyboardLanguage) {
        prefs.edit().putString(KEY_DEFAULT_LANGUAGE, language.prefValue).apply()
    }

    fun setThemeMode(mode: KeyboardThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.prefValue).apply()
    }

    private fun readSettings(): KeyboardSettings = KeyboardSettings(
        toneInputMode = ToneInputMode.fromPref(prefs.getString(KEY_TONE_MODE, ToneInputMode.LONG_PRESS.prefValue)),
        hanziConversionEnabled = prefs.getBoolean(KEY_HANZI_ENABLED, false),
        spanishAutocorrectEnabled = prefs.getBoolean(KEY_SPANISH_AUTOCORRECT, true),
        nextWordPredictionsEnabled = prefs.getBoolean(KEY_NEXT_WORD_PREDICTIONS, true),
        onlineTranslatorEnabled = prefs.getBoolean(KEY_ONLINE_TRANSLATOR, true),
        translatorSourceLang = prefs.getString(KEY_TRANSLATOR_SOURCE, "auto") ?: "auto",
        translatorTargetLang = prefs.getString(KEY_TRANSLATOR_TARGET, "zh-CN") ?: "zh-CN",
        spacebarSwipeToSwitch = prefs.getBoolean(KEY_SPACEBAR_SWIPE, true),
        showNumberRow = prefs.getBoolean(KEY_SHOW_NUMBER_ROW, true),
        hapticFeedback = prefs.getBoolean(KEY_HAPTIC_FEEDBACK, true),
        defaultLanguage = KeyboardLanguage.fromPref(
            prefs.getString(KEY_DEFAULT_LANGUAGE, KeyboardLanguage.PINYIN.prefValue)
        ),
        themeMode = KeyboardThemeMode.fromPref(
            prefs.getString(KEY_THEME_MODE, KeyboardThemeMode.OLED_BLACK.prefValue)
        ),
    )

    companion object {
        private const val PREFS_NAME = "pinyin_keyboard_prefs"
        private const val KEY_TONE_MODE = "tone_input_mode"
        private const val KEY_HANZI_ENABLED = "hanzi_conversion_enabled"
        private const val KEY_SPANISH_AUTOCORRECT = "spanish_autocorrect_enabled"
        private const val KEY_NEXT_WORD_PREDICTIONS = "next_word_predictions_enabled"
        private const val KEY_ONLINE_TRANSLATOR = "online_translator_enabled"
        private const val KEY_TRANSLATOR_SOURCE = "translator_source_lang"
        private const val KEY_TRANSLATOR_TARGET = "translator_target_lang"
        private const val KEY_SPACEBAR_SWIPE = "spacebar_swipe_to_switch"
        private const val KEY_SHOW_NUMBER_ROW = "show_number_row"
        private const val KEY_HAPTIC_FEEDBACK = "haptic_feedback"
        private const val KEY_DEFAULT_LANGUAGE = "default_language"
        private const val KEY_THEME_MODE = "theme_mode"
    }
}
