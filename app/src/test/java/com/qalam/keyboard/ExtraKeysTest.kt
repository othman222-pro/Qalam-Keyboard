package com.qalam.keyboard

import android.view.KeyEvent
import androidx.test.core.app.ApplicationProvider
import com.qalam.keyboard.common.PreferencesManager
import com.qalam.keyboard.extra_keys.ExtraKeyItem
import com.qalam.keyboard.extra_keys.ExtraKeyType
import com.qalam.keyboard.extra_keys.ExtraKeysDefaults
import com.qalam.keyboard.extra_keys.ModifierMode
import com.qalam.keyboard.extra_keys.ModifierState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExtraKeysTest {

    @Test
    fun defaultExtraKeysOrderMatchesSpecificationExactly() {
        val keys = ExtraKeysDefaults.defaultKeys()
        val labels = keys.map { it.label }
        assertEquals(
            listOf("Esc", "Alt", "Home", "^", "←", "→", "↓", "End", "Ctrl", "Tab"),
            labels
        )
    }

    @Test
    fun modifierStateSupportsSingleTapLongPressLockAndUnlock() {
        val state = ModifierState()
        assertEquals(ModifierMode.OFF, state.ctrl)
        assertEquals(ModifierMode.OFF, state.alt)

        // Single tap activates one-shot Ctrl
        assertEquals(ModifierMode.ACTIVE, state.onCtrlTap())
        assertTrue((state.currentMetaState() and KeyEvent.META_CTRL_ON) != 0)
        // One-shot clears after keypress
        state.consumeOneShot()
        assertEquals(ModifierMode.OFF, state.ctrl)

        // Long press locks Ctrl
        assertEquals(ModifierMode.LOCKED, state.onCtrlLongPress())
        state.consumeOneShot()
        assertEquals(ModifierMode.LOCKED, state.ctrl) // remains locked!
        // Tapping locked modifier unlocks it
        assertEquals(ModifierMode.OFF, state.onCtrlTap())

        // Same for Alt
        assertEquals(ModifierMode.ACTIVE, state.onAltTap())
        assertTrue((state.currentMetaState() and KeyEvent.META_ALT_ON) != 0)
        assertEquals(ModifierMode.LOCKED, state.onAltLongPress())
        state.consumeOneShot()
        assertEquals(ModifierMode.LOCKED, state.alt)
        assertEquals(ModifierMode.OFF, state.onAltTap())
    }

    @Test
    fun extraKeysEnabledStateAndCaretCustomizationPersist() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = PreferencesManager(context)
        assertTrue(prefs.extraKeysRowEnabled)

        prefs.extraKeysRowEnabled = false
        assertFalse(PreferencesManager(context).extraKeysRowEnabled)

        prefs.extraKeysRowEnabled = true
        assertTrue(PreferencesManager(context).extraKeysRowEnabled)

        prefs.caretKeyValue = "~"
        val reloaded = PreferencesManager(context)
        assertEquals("~", reloaded.caretKeyValue)
        assertEquals("~", reloaded.getExtraKeys().first { it.type == ExtraKeyType.CARET }.value)

        // Reset defaults
        reloaded.resetExtraKeysToDefault()
        assertEquals("^", PreferencesManager(context).caretKeyValue)
    }

    @Test
    fun customExtraKeysSerializeAndDeserializeSafely() {
        val custom = listOf(
            ExtraKeyItem("esc", ExtraKeyType.ESC, "Esc"),
            ExtraKeyItem("pipe", ExtraKeyType.CUSTOM_TEXT, "|", "|"),
            ExtraKeyItem("ctrl", ExtraKeyType.CTRL, "Ctrl")
        )
        val raw = ExtraKeysDefaults.serializeList(custom)
        val restored = ExtraKeysDefaults.deserializeList(raw)
        assertEquals(3, restored.size)
        assertEquals("|", restored[1].label)
        assertEquals("|", restored[1].value)
    }
}
