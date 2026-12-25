package com.qalam.keyboard.keyboard

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.qalam.keyboard.common.PreferencesManager

/**
 * Provides configurable haptic vibration and optional key click sounds.
 */
class KeyboardFeedback(
    private val context: Context,
    private val prefs: PreferencesManager
) {
    private val audioManager by lazy {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun onKeyPress(isSpecial: Boolean = false) {
        if (prefs.vibrationEnabled) {
            runCatching {
                val v = vibrator
                if (v != null && v.hasVibrator()) {
                    val ms = prefs.vibrationStrengthMs.toLong()
                    v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
                }
            }
        }
        if (prefs.keySoundEnabled) {
            runCatching {
                val effect = if (isSpecial) AudioManager.FX_KEYPRESS_SPACEBAR else AudioManager.FX_KEY_CLICK
                audioManager?.playSoundEffect(effect, -1.0f)
            }
        }
    }
}
