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
    val accentBackground: Int,
    val modifierActiveBackground: Int,
    val modifierLockedBackground: Int,
    val keyText: Int,
    val specialKeyText: Int,
    val accentText: Int,
    val hintText: Int,
    val divider: Int,
    val isDark: Boolean
)

object QalamTheme {
    val LIGHT_PALETTE = KeyboardPalette(
        background = Color.parseColor("#EEF2F6"),
        toolbarBackground = Color.parseColor("#E3E9F0"),
        extraBarBackground = Color.parseColor("#E8EDF4"),
        keyBackground = Color.parseColor("#FFFFFF"),
        keyPressed = Color.parseColor("#D6E0EC"),
        specialKeyBackground = Color.parseColor("#CBD6E4"),
        accentBackground = Color.parseColor("#0F6CBD"),
        modifierActiveBackground = Color.parseColor("#0F6CBD"),
        modifierLockedBackground = Color.parseColor("#0B4F8A"),
        keyText = Color.parseColor("#141C24"),
        specialKeyText = Color.parseColor("#1F2A36"),
        accentText = Color.parseColor("#FFFFFF"),
        hintText = Color.parseColor("#5C6B7A"),
        divider = Color.parseColor("#CFD8E3"),
        isDark = false
    )

    val DARK_PALETTE = KeyboardPalette(
        background = Color.parseColor("#151A21"),
        toolbarBackground = Color.parseColor("#1D242E"),
        extraBarBackground = Color.parseColor("#1A2029"),
        keyBackground = Color.parseColor("#28313D"),
        keyPressed = Color.parseColor("#394657"),
        specialKeyBackground = Color.parseColor("#202833"),
        accentBackground = Color.parseColor("#3B8DF2"),
        modifierActiveBackground = Color.parseColor("#3B8DF2"),
        modifierLockedBackground = Color.parseColor("#F59E0B"),
        keyText = Color.parseColor("#F2F5F8"),
        specialKeyText = Color.parseColor("#C7D2DF"),
        accentText = Color.parseColor("#FFFFFF"),
        hintText = Color.parseColor("#8FA0B3"),
        divider = Color.parseColor("#2D3745"),
        isDark = true
    )

    val OLED_PALETTE = KeyboardPalette(
        background = Color.parseColor("#000000"),
        toolbarBackground = Color.parseColor("#0B0D10"),
        extraBarBackground = Color.parseColor("#080A0D"),
        keyBackground = Color.parseColor("#171B21"),
        keyPressed = Color.parseColor("#262D37"),
        specialKeyBackground = Color.parseColor("#101419"),
        accentBackground = Color.parseColor("#3B8DF2"),
        modifierActiveBackground = Color.parseColor("#3B8DF2"),
        modifierLockedBackground = Color.parseColor("#F59E0B"),
        keyText = Color.parseColor("#F5F7FA"),
        specialKeyText = Color.parseColor("#B8C4D4"),
        accentText = Color.parseColor("#FFFFFF"),
        hintText = Color.parseColor("#7D8DA0"),
        divider = Color.parseColor("#1E242D"),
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
