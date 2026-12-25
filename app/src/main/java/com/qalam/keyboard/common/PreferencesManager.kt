package com.qalam.keyboard.common

import android.content.Context
import android.content.SharedPreferences
import com.qalam.keyboard.extra_keys.ExtraKeyItem
import com.qalam.keyboard.extra_keys.ExtraKeysDefaults
import com.qalam.keyboard.themes.AppThemeMode

/**
 * Persistent preferences wrapper using SharedPreferences.
 * Preserves all user settings across keyboard dismissal, app restarts,
 * device reboots, and application updates.
 */
class PreferencesManager(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var activeLanguage: String
        get() = prefs.getString(KEY_ACTIVE_LANGUAGE, LANG_ARABIC) ?: LANG_ARABIC
        set(value) = prefs.edit().putString(KEY_ACTIVE_LANGUAGE, value).apply()

    var defaultLanguage: String
        get() = prefs.getString(KEY_DEFAULT_LANGUAGE, LANG_ARABIC) ?: LANG_ARABIC
        set(value) = prefs.edit().putString(KEY_DEFAULT_LANGUAGE, value).apply()

    var appLocale: String
        get() = prefs.getString(KEY_APP_LOCALE, "system") ?: "system"
        set(value) = prefs.edit().putString(KEY_APP_LOCALE, value).apply()

    var themeMode: AppThemeMode
        get() = AppThemeMode.fromPref(prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.prefValue))
        set(value) = prefs.edit().putString(KEY_THEME_MODE, value.prefValue).apply()

    var keyboardHeightScale: Float
        get() = prefs.getFloat(KEY_HEIGHT_SCALE, 1.0f).coerceIn(0.75f, 1.45f)
        set(value) = prefs.edit().putFloat(KEY_HEIGHT_SCALE, value.coerceIn(0.75f, 1.45f)).apply()

    var keySizeScale: Float
        get() = prefs.getFloat(KEY_SIZE_SCALE, 1.0f).coerceIn(0.8f, 1.25f)
        set(value) = prefs.edit().putFloat(KEY_SIZE_SCALE, value.coerceIn(0.8f, 1.25f)).apply()

    var vibrationEnabled: Boolean
        get() = prefs.getBoolean(KEY_VIBRATION_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_VIBRATION_ENABLED, value).apply()

    var vibrationStrengthMs: Int
        get() = prefs.getInt(KEY_VIBRATION_MS, 18).coerceIn(5, 60)
        set(value) = prefs.edit().putInt(KEY_VIBRATION_MS, value.coerceIn(5, 60)).apply()

    var keySoundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_SOUND_ENABLED, value).apply()

    var suggestionsEnabled: Boolean
        get() = prefs.getBoolean(KEY_SUGGESTIONS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_SUGGESTIONS_ENABLED, value).apply()

    var nextWordPredictionEnabled: Boolean
        get() = prefs.getBoolean(KEY_NEXT_WORD_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_NEXT_WORD_ENABLED, value).apply()

    var autocorrectEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTOCORRECT_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTOCORRECT_ENABLED, value).apply()

    var learningEnabled: Boolean
        get() = prefs.getBoolean(KEY_LEARNING_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_LEARNING_ENABLED, value).apply()

    var clipboardHistoryEnabled: Boolean
        get() = prefs.getBoolean(KEY_CLIPBOARD_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_CLIPBOARD_ENABLED, value).apply()

    var clipboardMaxUnpinned: Int
        get() = prefs.getInt(KEY_CLIPBOARD_MAX_UNPINNED, DEFAULT_CLIPBOARD_MAX_UNPINNED).coerceIn(5, 500)
        set(value) = prefs.edit().putInt(KEY_CLIPBOARD_MAX_UNPINNED, value.coerceIn(5, 500)).apply()

    var clipboardRetentionHours: Int
        get() = prefs.getInt(KEY_CLIPBOARD_RETENTION_HOURS, DEFAULT_CLIPBOARD_RETENTION_HOURS).coerceIn(1, 720)
        set(value) = prefs.edit().putInt(KEY_CLIPBOARD_RETENTION_HOURS, value.coerceIn(1, 720)).apply()

    /**
     * Persistent extra keys row enabled flag.
     * Remains enabled after keyboard dismissal, app switch, restart, and reboot
     * until explicitly disabled by the user.
     */
    var extraKeysRowEnabled: Boolean
        get() = prefs.getBoolean(KEY_EXTRA_KEYS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_EXTRA_KEYS_ENABLED, value).apply()

    var caretKeyValue: String
        get() = prefs.getString(KEY_CARET_VALUE, ExtraKeysDefaults.DEFAULT_CARET_VALUE)
            ?.ifEmpty { ExtraKeysDefaults.DEFAULT_CARET_VALUE }
            ?: ExtraKeysDefaults.DEFAULT_CARET_VALUE
        set(value) = prefs.edit().putString(
            KEY_CARET_VALUE,
            value.ifEmpty { ExtraKeysDefaults.DEFAULT_CARET_VALUE }
        ).apply()

    fun getExtraKeys(): List<ExtraKeyItem> {
        val raw = prefs.getString(KEY_EXTRA_KEYS_LIST, null)
        return ExtraKeysDefaults.deserializeList(raw, caretKeyValue)
    }

    fun saveExtraKeys(keys: List<ExtraKeyItem>) {
        prefs.edit().putString(KEY_EXTRA_KEYS_LIST, ExtraKeysDefaults.serializeList(keys)).apply()
    }

    fun resetExtraKeysToDefault() {
        prefs.edit()
            .putString(KEY_CARET_VALUE, ExtraKeysDefaults.DEFAULT_CARET_VALUE)
            .remove(KEY_EXTRA_KEYS_LIST)
            .apply()
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        const val PREFS_NAME = "qalam_keyboard_prefs"
        const val LANG_ARABIC = "ar"
        const val LANG_ENGLISH = "en"

        const val DEFAULT_CLIPBOARD_MAX_UNPINNED = 30
        const val DEFAULT_CLIPBOARD_RETENTION_HOURS = 48

        const val KEY_ACTIVE_LANGUAGE = "active_language"
        const val KEY_DEFAULT_LANGUAGE = "default_language"
        const val KEY_APP_LOCALE = "app_locale"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_HEIGHT_SCALE = "height_scale"
        const val KEY_SIZE_SCALE = "size_scale"
        const val KEY_VIBRATION_ENABLED = "vibration_enabled"
        const val KEY_VIBRATION_MS = "vibration_ms"
        const val KEY_SOUND_ENABLED = "sound_enabled"
        const val KEY_SUGGESTIONS_ENABLED = "suggestions_enabled"
        const val KEY_NEXT_WORD_ENABLED = "next_word_enabled"
        const val KEY_AUTOCORRECT_ENABLED = "autocorrect_enabled"
        const val KEY_LEARNING_ENABLED = "learning_enabled"
        const val KEY_CLIPBOARD_ENABLED = "clipboard_enabled"
        const val KEY_CLIPBOARD_MAX_UNPINNED = "clipboard_max_unpinned"
        const val KEY_CLIPBOARD_RETENTION_HOURS = "clipboard_retention_hours"
        const val KEY_EXTRA_KEYS_ENABLED = "extra_keys_enabled"
        const val KEY_CARET_VALUE = "caret_key_value"
        const val KEY_EXTRA_KEYS_LIST = "extra_keys_list"
    }
}
