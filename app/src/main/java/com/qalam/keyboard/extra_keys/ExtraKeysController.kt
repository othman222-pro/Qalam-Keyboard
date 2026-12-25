package com.qalam.keyboard.extra_keys

import android.os.SystemClock
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.inputmethod.InputConnection

enum class ModifierMode {
    OFF,
    ACTIVE, // one-shot: applies to next keypress then resets to OFF
    LOCKED  // stays active until explicitly tapped again
}

/**
 * Tracks Ctrl and Alt modifier states with single-tap activation,
 * long-press locking, and unlock-on-tap behavior.
 */
class ModifierState {
    var ctrl: ModifierMode = ModifierMode.OFF
        private set
    var alt: ModifierMode = ModifierMode.OFF
        private set

    fun onCtrlTap(): ModifierMode {
        ctrl = when (ctrl) {
            ModifierMode.OFF -> ModifierMode.ACTIVE
            ModifierMode.ACTIVE -> ModifierMode.OFF
            ModifierMode.LOCKED -> ModifierMode.OFF
        }
        return ctrl
    }

    fun onCtrlLongPress(): ModifierMode {
        ctrl = if (ctrl == ModifierMode.LOCKED) ModifierMode.OFF else ModifierMode.LOCKED
        return ctrl
    }

    fun onAltTap(): ModifierMode {
        alt = when (alt) {
            ModifierMode.OFF -> ModifierMode.ACTIVE
            ModifierMode.ACTIVE -> ModifierMode.OFF
            ModifierMode.LOCKED -> ModifierMode.OFF
        }
        return alt
    }

    fun onAltLongPress(): ModifierMode {
        alt = if (alt == ModifierMode.LOCKED) ModifierMode.OFF else ModifierMode.LOCKED
        return alt
    }

    fun hasActiveModifier(): Boolean = ctrl != ModifierMode.OFF || alt != ModifierMode.OFF

    fun currentMetaState(): Int {
        var meta = 0
        if (ctrl != ModifierMode.OFF) {
            meta = meta or KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        }
        if (alt != ModifierMode.OFF) {
            meta = meta or KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON
        }
        return meta
    }

    /**
     * Consumes one-shot ACTIVE modifiers after a key event is dispatched.
     * LOCKED modifiers remain active until unlocked by the user.
     */
    fun consumeOneShot() {
        if (ctrl == ModifierMode.ACTIVE) ctrl = ModifierMode.OFF
        if (alt == ModifierMode.ACTIVE) alt = ModifierMode.OFF
    }

    fun resetAll() {
        ctrl = ModifierMode.OFF
        alt = ModifierMode.OFF
    }
}

/**
 * Sends real Android KeyEvents for extra keys and modifier combinations.
 * Note: individual Android apps decide how to handle synthetic KeyEvents.
 */
class ExtraKeysController(
    val modifierState: ModifierState = ModifierState()
) {
    fun handleKeyTap(
        item: ExtraKeyItem,
        ic: InputConnection?,
        customCaretValue: String = ExtraKeysDefaults.DEFAULT_CARET_VALUE
    ): Boolean {
        return when (item.type) {
            ExtraKeyType.CTRL -> {
                modifierState.onCtrlTap()
                true
            }
            ExtraKeyType.ALT -> {
                modifierState.onAltTap()
                true
            }
            ExtraKeyType.ESC -> sendKeyCode(ic, KeyEvent.KEYCODE_ESCAPE)
            ExtraKeyType.HOME -> sendKeyCode(ic, KeyEvent.KEYCODE_MOVE_HOME)
            ExtraKeyType.END -> sendKeyCode(ic, KeyEvent.KEYCODE_MOVE_END)
            ExtraKeyType.TAB -> sendKeyCode(ic, KeyEvent.KEYCODE_TAB)
            ExtraKeyType.ARROW_LEFT -> sendKeyCode(ic, KeyEvent.KEYCODE_DPAD_LEFT)
            ExtraKeyType.ARROW_RIGHT -> sendKeyCode(ic, KeyEvent.KEYCODE_DPAD_RIGHT)
            ExtraKeyType.ARROW_DOWN -> sendKeyCode(ic, KeyEvent.KEYCODE_DPAD_DOWN)
            ExtraKeyType.ARROW_UP -> sendKeyCode(ic, KeyEvent.KEYCODE_DPAD_UP)
            ExtraKeyType.CARET -> {
                val text = customCaretValue.ifEmpty { ExtraKeysDefaults.DEFAULT_CARET_VALUE }
                if (modifierState.hasActiveModifier() && text.length == 1) {
                    sendModifiedChar(ic, text[0])
                } else {
                    ic?.commitText(text, 1) ?: false
                }
            }
            ExtraKeyType.CUSTOM_TEXT -> {
                val text = item.value.ifEmpty { item.label }
                if (modifierState.hasActiveModifier() && text.length == 1) {
                    sendModifiedChar(ic, text[0])
                } else {
                    ic?.commitText(text, 1) ?: false
                }
            }
        }
    }

    fun handleKeyLongPress(item: ExtraKeyItem): Boolean {
        return when (item.type) {
            ExtraKeyType.CTRL -> {
                modifierState.onCtrlLongPress()
                true
            }
            ExtraKeyType.ALT -> {
                modifierState.onAltLongPress()
                true
            }
            else -> false
        }
    }

    fun sendModifiedChar(ic: InputConnection?, ch: Char): Boolean {
        if (ic == null || !modifierState.hasActiveModifier()) return false
        val keyCode = charToKeyCode(ch) ?: return false
        return sendKeyCode(ic, keyCode)
    }

    fun sendKeyCode(ic: InputConnection?, keyCode: Int): Boolean {
        if (ic == null) return false
        val meta = modifierState.currentMetaState()
        val now = SystemClock.uptimeMillis()
        val down = KeyEvent(
            now, now, KeyEvent.ACTION_DOWN, keyCode, 0, meta,
            KeyCharacterMap.VIRTUAL_KEYBOARD, 0,
            KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE
        )
        val up = KeyEvent(
            now, now, KeyEvent.ACTION_UP, keyCode, 0, meta,
            KeyCharacterMap.VIRTUAL_KEYBOARD, 0,
            KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE
        )
        val downOk = ic.sendKeyEvent(down)
        val upOk = ic.sendKeyEvent(up)
        modifierState.consumeOneShot()
        return downOk || upOk
    }

    private fun charToKeyCode(ch: Char): Int? {
        val lower = ch.lowercaseChar()
        return when (lower) {
            in 'a'..'z' -> KeyEvent.KEYCODE_A + (lower - 'a')
            in '0'..'9' -> KeyEvent.KEYCODE_0 + (lower - '0')
            '[' -> KeyEvent.KEYCODE_LEFT_BRACKET
            ']' -> KeyEvent.KEYCODE_RIGHT_BRACKET
            '\\' -> KeyEvent.KEYCODE_BACKSLASH
            '/' -> KeyEvent.KEYCODE_SLASH
            '-' -> KeyEvent.KEYCODE_MINUS
            '=' -> KeyEvent.KEYCODE_EQUALS
            ';' -> KeyEvent.KEYCODE_SEMICOLON
            ',' -> KeyEvent.KEYCODE_COMMA
            '.' -> KeyEvent.KEYCODE_PERIOD
            ' ' -> KeyEvent.KEYCODE_SPACE
            else -> null
        }
    }
}
