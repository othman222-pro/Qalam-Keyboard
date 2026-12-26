package com.qalam.keyboard

import com.qalam.keyboard.keyboard.KeyAction
import com.qalam.keyboard.keyboard.KeyboardLanguage
import com.qalam.keyboard.keyboard.KeyboardLayouts
import com.qalam.keyboard.keyboard.KeyboardMode
import com.qalam.keyboard.keyboard.ShiftState
import com.qalam.keyboard.keyboard.TopBarState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartToolbarAndRedesignTest {

    @Test
    fun smartTopBarShowsToolbarWhenNoSuggestionsAndNotExpanded() {
        assertEquals(
            TopBarState.TOOLBAR,
            TopBarState.resolve(extraKeysExpanded = false, hasSuggestionsOrUndo = false)
        )
    }

    @Test
    fun smartTopBarSwitchesToSuggestionsWhenAvailable() {
        assertEquals(
            TopBarState.SUGGESTIONS,
            TopBarState.resolve(extraKeysExpanded = false, hasSuggestionsOrUndo = true)
        )
    }

    @Test
    fun smartTopBarExpandsExtraKeysOverToolbarAndSuggestions() {
        assertEquals(
            TopBarState.EXTRA_KEYS,
            TopBarState.resolve(extraKeysExpanded = true, hasSuggestionsOrUndo = false)
        )
        assertEquals(
            TopBarState.EXTRA_KEYS,
            TopBarState.resolve(extraKeysExpanded = true, hasSuggestionsOrUndo = true)
        )
    }

    @Test
    fun closingExtraKeysRestoresSuggestionsIfAvailableElseToolbar() {
        // Closing extra keys while typing a word restores suggestions
        assertEquals(
            TopBarState.SUGGESTIONS,
            TopBarState.resolve(extraKeysExpanded = false, hasSuggestionsOrUndo = true)
        )
        // Closing extra keys with no active suggestions restores default toolbar
        assertEquals(
            TopBarState.TOOLBAR,
            TopBarState.resolve(extraKeysExpanded = false, hasSuggestionsOrUndo = false)
        )
    }

    @Test
    fun arabicLayoutHasSuperscriptArabicIndicDigitHintsAndPillModeSwitch() {
        val rows = KeyboardLayouts.getRows(KeyboardLanguage.ARABIC, KeyboardMode.ALPHA, ShiftState.OFF)
        assertEquals(4, rows.size)
        val topHints = rows[0].mapNotNull { it.hint }
        assertEquals(listOf("١", "٢", "٣", "٤", "٥", "٦", "٧", "٨", "٩", "٠"), topHints)

        val bottomRow = rows[3]
        assertTrue(bottomRow.any { it.label == "؟٣٢١" && it.isPill && it.action == KeyAction.MODE_SYMBOLS })
        assertTrue(bottomRow.any { it.action == KeyAction.SWITCH_LANG })
        assertTrue(bottomRow.any { it.label == "العربية" && it.action == KeyAction.SPACE })
        assertTrue(bottomRow.any { it.action == KeyAction.ENTER && it.isAccent && it.isPill })
    }

    @Test
    fun symbolsPrimaryAndSecondaryMatchReferenceStructure() {
        val sym1 = KeyboardLayouts.getRows(KeyboardLanguage.ARABIC, KeyboardMode.SYMBOLS, ShiftState.OFF)
        val sym1Labels = sym1.flatten().map { it.label }
        assertTrue(sym1Labels.contains("١"))
        assertTrue(sym1Labels.contains("﷼"))
        assertTrue(sym1Labels.contains("؟"))
        assertTrue(sym1.flatten().any { it.action == KeyAction.MODE_SYMBOLS2 })
        assertTrue(sym1.flatten().any { it.action == KeyAction.MODE_NUMPAD })

        val sym2 = KeyboardLayouts.getRows(KeyboardLanguage.ARABIC, KeyboardMode.SYMBOLS2, ShiftState.OFF)
        val sym2Labels = sym2.flatten().map { it.label }
        assertTrue(sym2Labels.contains("√"))
        assertTrue(sym2Labels.contains("π"))
        assertTrue(sym2Labels.contains("§"))
        assertTrue(sym2Labels.contains("«"))
        assertTrue(sym2Labels.contains("»"))
        assertTrue(sym2.flatten().any { it.action == KeyAction.MODE_SYMBOLS })
        assertTrue(sym2.flatten().any { it.action == KeyAction.MODE_NUMPAD })
    }

    @Test
    fun calculatorNumpadMatchesReferenceGrid() {
        val numpad = KeyboardLayouts.getRows(KeyboardLanguage.ARABIC, KeyboardMode.NUMPAD, ShiftState.OFF)
        assertEquals(4, numpad.size)
        val labels = numpad.flatten().map { it.label }
        assertTrue(labels.containsAll(listOf("+", "-", "*", "/", "1", "2", "3", "4", "5", "6", "7", "8", "9", "0", "%", "أبج")))
        assertTrue(numpad.flatten().any { it.action == KeyAction.MODE_ALPHA && it.isPill })
        assertTrue(numpad.flatten().any { it.action == KeyAction.BACKSPACE })
        assertTrue(numpad.flatten().any { it.action == KeyAction.ENTER && it.isAccent })
    }
}
