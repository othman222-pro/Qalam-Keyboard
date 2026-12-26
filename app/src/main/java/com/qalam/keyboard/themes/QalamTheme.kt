package com.qalam.keyboard.themes

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import androidx.appcompat.app.AppCompatDelegate

enum class AppThemeMode(val prefValue: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark"),
    OLED("oled");

    companion object {
        fun fromPref(value: String?): AppThemeMode {
            return entries.firstOrNull { it.prefValue == value } ?: SYSTEM
        }
    }
}

data class KeyboardPalette(
    val background: Int,
    val toolbarBackground: Int,
    val extraBarBackground: Int,
    val keyBackground: Int,
    val keyPressed: Int,
    val specialKeyBackground: Int,
    val modePillBackground: Int,
    val accentBackground: Int,
    val modifierActiveBackground: Int,
    val modifierLockedBackground: Int,
    val keyText: Int,
    val specialKeyText: Int,
    val accentText: Int,
    val hintText: Int,
    val divider: Int,
    val clipboardBg: Int,
    val clipboardTabBarBg: Int,
    val clipboardTabActive: Int,
    val clipboardBottomBarBg: Int,
    val clipboardRowDivider: Int,
    val isDark: Boolean
)

object QalamTheme {
    val LIGHT_PALETTE = KeyboardPalette(
        background = Color.parseColor("#ECEFF4"),
        toolbarBackground = Color.parseColor("#ECEFF4"),
        extraBarBackground = Color.parseColor("#E3EBF5"),
        keyBackground = Color.parseColor("#FFFFFF"),
        keyPressed = Color.parseColor("#D5E1EF"),
        specialKeyBackground = Color.parseColor("#D3E2F4"),
        modePillBackground = Color.parseColor("#BCCAD8"),
        accentBackground = Color.parseColor("#A8CEF7"),
        modifierActiveBackground = Color.parseColor("#0F6CBD"),
        modifierLockedBackground = Color.parseColor("#D97706"),
        keyText = Color.parseColor("#1B1F24"),
        specialKeyText = Color.parseColor("#1F242B"),
        accentText = Color.parseColor("#18202B"),
        hintText = Color.parseColor("#4A5568"),
        divider = Color.parseColor("#C8D1DC"),
        clipboardBg = Color.parseColor("#F5F7FA"),
        clipboardTabBarBg = Color.parseColor("#E6ECF4"),
        clipboardTabActive = Color.parseColor("#0F6CBD"),
        clipboardBottomBarBg = Color.parseColor("#165E73"),
        clipboardRowDivider = Color.parseColor("#DCE3EC"),
        isDark = false
    )

    val DARK_PALETTE = KeyboardPalette(
        background = Color.parseColor("#141920"),
        toolbarBackground = Color.parseColor("#141920"),
        extraBarBackground = Color.parseColor("#1C242E"),
        keyBackground = Color.parseColor("#2A3340"),
        keyPressed = Color.parseColor("#3B485A"),
        specialKeyBackground = Color.parseColor("#222B37"),
        modePillBackground = Color.parseColor("#303C4C"),
        accentBackground = Color.parseColor("#5CA5F5"),
        modifierActiveBackground = Color.parseColor("#3B8DF2"),
        modifierLockedBackground = Color.parseColor("#F59E0B"),
        keyText = Color.parseColor("#F1F5F9"),
        specialKeyText = Color.parseColor("#D6E0EC"),
        accentText = Color.parseColor("#0D1520"),
        hintText = Color.parseColor("#9AA9BC"),
        divider = Color.parseColor("#334152"),
        clipboardBg = Color.parseColor("#121518"),
        clipboardTabBarBg = Color.parseColor("#1C2025"),
        clipboardTabActive = Color.parseColor("#38BDF8"),
        clipboardBottomBarBg = Color.parseColor("#155E75"),
        clipboardRowDivider = Color.parseColor("#2A3038"),
        isDark = true
    )

    val OLED_PALETTE = KeyboardPalette(
        background = Color.parseColor("#000000"),
        toolbarBackground = Color.parseColor("#000000"),
        extraBarBackground = Color.parseColor("#0C1014"),
        keyBackground = Color.parseColor("#1A1F26"),
        keyPressed = Color.parseColor("#2A323E"),
        specialKeyBackground = Color.parseColor("#12161C"),
        modePillBackground = Color.parseColor("#212933"),
        accentBackground = Color.parseColor("#5CA5F5"),
        modifierActiveBackground = Color.parseColor("#3B8DF2"),
        modifierLockedBackground = Color.parseColor("#F59E0B"),
        keyText = Color.parseColor("#F5F7FA"),
        specialKeyText = Color.parseColor("#C7D2DF"),
        accentText = Color.parseColor("#0A1018"),
        hintText = Color.parseColor("#8898AA"),
        divider = Color.parseColor("#252C36"),
        clipboardBg = Color.parseColor("#050505"),
        clipboardTabBarBg = Color.parseColor("#111317"),
        clipboardTabActive = Color.parseColor("#38BDF8"),
        clipboardBottomBarBg = Color.parseColor("#124E61"),
        clipboardRowDivider = Color.parseColor("#1F242B"),
        isDark = true
    )

    fun resolvePalette(context: Context, mode: AppThemeMode): KeyboardPalette {
        return when (mode) {
            AppThemeMode.LIGHT -> LIGHT_PALETTE
            AppThemeMode.DARK -> DARK_PALETTE
            AppThemeMode.OLED -> OLED_PALETTE
            AppThemeMode.SYSTEM -> {
                val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                if (night == Configuration.UI_MODE_NIGHT_YES) DARK_PALETTE else LIGHT_PALETTE
            }
        }
    }

    fun applyAppTheme(mode: AppThemeMode) {
        val delegateMode = when (mode) {
            AppThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            AppThemeMode.DARK, AppThemeMode.OLED -> AppCompatDelegate.MODE_NIGHT_YES
            AppThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        AppCompatDelegate.setDefaultNightMode(delegateMode)
    }
}
