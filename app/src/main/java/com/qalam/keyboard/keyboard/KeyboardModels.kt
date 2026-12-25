package com.qalam.keyboard.keyboard

enum class KeyboardLanguage(val code: String) {
    ARABIC("ar"),
    ENGLISH("en");

    fun toggle(): KeyboardLanguage = if (this == ARABIC) ENGLISH else ARABIC

    companion object {
        fun fromCode(code: String?): KeyboardLanguage {
            return if (code == "en") ENGLISH else ARABIC
        }
    }
}

enum class KeyboardMode {
    ALPHA,
    NUMBERS,
    SYMBOLS
}

enum class ShiftState {
    OFF,
    ONCE,
    CAPS_LOCK;

    fun nextOnTap(): ShiftState = when (this) {
        OFF -> ONCE
        ONCE -> OFF
        CAPS_LOCK -> OFF
    }

    fun nextOnLongPress(): ShiftState = when (this) {
        CAPS_LOCK -> OFF
        else -> CAPS_LOCK
    }

    fun isUpper(): Boolean = this != OFF
}

enum class KeyAction {
    CHARACTER,
    BACKSPACE,
    ENTER,
    SHIFT,
    SPACE,
    SWITCH_LANG,
    MODE_NUMBERS,
    MODE_SYMBOLS,
    MODE_ALPHA
}

data class KeySpec(
    val label: String,
    val output: String = label,
    val action: KeyAction = KeyAction.CHARACTER,
    val weight: Float = 1.0f,
    val isSpecial: Boolean = false,
    val alternates: List<String> = emptyList()
)
