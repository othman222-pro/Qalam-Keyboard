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
    SYMBOLS,   // Primary symbols + digit row (؟٣٢١ / ?123)
    SYMBOLS2,  // Secondary symbols (=\<)
    NUMPAD,    // Calculator-style numeric keypad (12/34)
    /** Alias kept for backward compatibility with older references */
    NUMBERS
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
    MODE_NUMPAD,
    MODE_SYMBOLS,
    MODE_SYMBOLS2,
    MODE_ALPHA
}

/**
 * Defines which content occupies the single fixed-height Smart Top Bar.
 */
enum class TopBarState {
    TOOLBAR,
    SUGGESTIONS,
    EXTRA_KEYS;

    companion object {
        /**
         * Determines the active Smart Top Bar state deterministically:
         * 1. If utility/extra keys row is expanded -> EXTRA_KEYS
         * 2. Else if suggestions or undo chip are available -> SUGGESTIONS
         * 3. Else -> TOOLBAR (clipboard, », theme, settings)
         */
        fun resolve(
            extraKeysExpanded: Boolean,
            hasSuggestionsOrUndo: Boolean
        ): TopBarState {
            return when {
                extraKeysExpanded -> EXTRA_KEYS
                hasSuggestionsOrUndo -> SUGGESTIONS
                else -> TOOLBAR
            }
        }
    }
}

data class KeySpec(
    val label: String,
    val output: String = label,
    val action: KeyAction = KeyAction.CHARACTER,
    val weight: Float = 1.0f,
    val isSpecial: Boolean = false,
    val isPill: Boolean = false,
    val isAccent: Boolean = false,
    val hint: String? = null,
    val alternates: List<String> = emptyList()
)
