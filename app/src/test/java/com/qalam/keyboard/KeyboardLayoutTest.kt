package com.qalam.keyboard

import android.text.InputType
import android.view.inputmethod.EditorInfo
import com.qalam.keyboard.common.InputTypeHelper
import com.qalam.keyboard.keyboard.KeyAction
import com.qalam.keyboard.keyboard.KeyboardLanguage
import com.qalam.keyboard.keyboard.KeyboardLayouts
import com.qalam.keyboard.keyboard.KeyboardMode
import com.qalam.keyboard.keyboard.ShiftState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardLayoutTest {

    @Test
    fun arabicLayoutContainsCoreLettersAndControls() {
        val rows = KeyboardLayouts.getRows(KeyboardLanguage.ARABIC, KeyboardMode.ALPHA, ShiftState.OFF)
        assertEquals(4, rows.size)
        val labels = rows.flatten().map { it.label }
        assertTrue(labels.contains("ض"))
        assertTrue(labels.contains("م"))
        assertTrue(labels.contains("ر"))
        assertTrue(labels.contains("ا"))
        assertTrue(labels.contains("،"))
        assertTrue(rows.flatten().any { it.action == KeyAction.SWITCH_LANG })
        assertTrue(rows.flatten().any { it.action == KeyAction.BACKSPACE })
        assertTrue(rows.flatten().any { it.action == KeyAction.SPACE })
        assertTrue(rows.flatten().any { it.action == KeyAction.ENTER })
    }

    @Test
    fun englishLayoutRespectsShiftAndCapsLock() {
        val lowerRows = KeyboardLayouts.getRows(KeyboardLanguage.ENGLISH, KeyboardMode.ALPHA, ShiftState.OFF)
        assertTrue(lowerRows.flatten().any { it.output == "q" })

        val upperRows = KeyboardLayouts.getRows(KeyboardLanguage.ENGLISH, KeyboardMode.ALPHA, ShiftState.ONCE)
        assertTrue(upperRows.flatten().any { it.output == "Q" })

        val capsRows = KeyboardLayouts.getRows(KeyboardLanguage.ENGLISH, KeyboardMode.ALPHA, ShiftState.CAPS_LOCK)
        assertTrue(capsRows.flatten().any { it.output == "A" })
    }

    @Test
    fun shiftStateTransitionsWorkCorrectly() {
        assertEquals(ShiftState.ONCE, ShiftState.OFF.nextOnTap())
        assertEquals(ShiftState.OFF, ShiftState.ONCE.nextOnTap())
        assertEquals(ShiftState.CAPS_LOCK, ShiftState.OFF.nextOnLongPress())
        assertEquals(ShiftState.CAPS_LOCK, ShiftState.ONCE.nextOnLongPress())
        assertEquals(ShiftState.OFF, ShiftState.CAPS_LOCK.nextOnLongPress())
        assertEquals(ShiftState.OFF, ShiftState.CAPS_LOCK.nextOnTap())
    }

    @Test
    fun languageToggleSwitchesBetweenArabicAndEnglish() {
        assertEquals(KeyboardLanguage.ENGLISH, KeyboardLanguage.ARABIC.toggle())
        assertEquals(KeyboardLanguage.ARABIC, KeyboardLanguage.ENGLISH.toggle())
    }

    @Test
    fun numbersAndSymbolsLayoutsContainExpectedKeys() {
        val nums = KeyboardLayouts.getRows(KeyboardLanguage.ENGLISH, KeyboardMode.SYMBOLS, ShiftState.OFF)
        val numLabels = nums.flatten().map { it.label }
        assertTrue(numLabels.contains("1"))
        assertTrue(numLabels.contains("0"))
        assertTrue(nums.flatten().any { it.action == KeyAction.MODE_SYMBOLS2 })
        assertTrue(nums.flatten().any { it.action == KeyAction.MODE_NUMPAD })
        assertTrue(nums.flatten().any { it.action == KeyAction.MODE_ALPHA })

        val syms = KeyboardLayouts.getRows(KeyboardLanguage.ARABIC, KeyboardMode.SYMBOLS2, ShiftState.OFF)
        val symLabels = syms.flatten().map { it.label }
        assertTrue(symLabels.contains("{"))
        assertTrue(symLabels.contains("}"))
        assertTrue(symLabels.contains("^"))
    }

    @Test
    fun inputTypeHelperBlocksPasswordAndNoPersonalizedLearning() {
        val passwordInfo = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val pwProfile = InputTypeHelper.analyze(passwordInfo)
        assertTrue(pwProfile.isPassword)
        assertFalse(pwProfile.allowsLearning)
        assertFalse(pwProfile.allowsClipboardCapture)
        assertFalse(pwProfile.allowsAutocorrect)

        val incognitoInfo = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        }
        val incProfile = InputTypeHelper.analyze(incognitoInfo)
        assertTrue(incProfile.isNoPersonalizedLearning)
        assertFalse(incProfile.allowsLearning)
        assertFalse(incProfile.allowsClipboardCapture)

        val numInfo = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        assertTrue(InputTypeHelper.analyze(numInfo).isNumeric)

        val multiInfo = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        assertTrue(InputTypeHelper.analyze(multiInfo).isMultiline)
    }
}
