package com.qalam.keyboard.settings

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.graphics.Typeface
import com.qalam.keyboard.R
import com.qalam.keyboard.common.PreferencesManager

class KeyboardSettingsActivity : BaseSettingsActivity() {
    override fun getScreenTitle(): String = getString(R.string.title_keyboard_settings)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        addSliderCard(
            title = getString(R.string.pref_keyboard_height),
            valueFrom = 0.75f,
            valueTo = 1.45f,
            stepSize = 0.05f,
            initialValue = prefs.keyboardHeightScale,
            formatter = { "${(it * 100).toInt()}%" }
        ) { prefs.keyboardHeightScale = it }

        addSliderCard(
            title = getString(R.string.pref_key_size),
            valueFrom = 0.80f,
            valueTo = 1.25f,
            stepSize = 0.05f,
            initialValue = prefs.keySizeScale,
            formatter = { "${(it * 100).toInt()}%" }
        ) { prefs.keySizeScale = it }

        addSwitchCard(
            title = getString(R.string.pref_vibration),
            initialChecked = prefs.vibrationEnabled
        ) { prefs.vibrationEnabled = it }

        addSliderCard(
            title = getString(R.string.pref_vibration_strength),
            valueFrom = 5f,
            valueTo = 60f,
            stepSize = 1f,
            initialValue = prefs.vibrationStrengthMs.toFloat(),
            formatter = { "${it.toInt()} ms" }
        ) { prefs.vibrationStrengthMs = it.toInt() }

        addSwitchCard(
            title = getString(R.string.pref_key_sound),
            initialChecked = prefs.keySoundEnabled
        ) { prefs.keySoundEnabled = it }

        // Default keyboard language
        val langCard = makeCard(10)
        val langCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        langCol.addView(TextView(this).apply {
            text = getString(R.string.pref_default_language)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
        })
        val langGroup = RadioGroup(this)
        val arBtn = RadioButton(this).apply { text = getString(R.string.lang_arabic); id = 101 }
        val enBtn = RadioButton(this).apply { text = getString(R.string.lang_english); id = 102 }
        langGroup.addView(arBtn)
        langGroup.addView(enBtn)
        if (prefs.defaultLanguage == PreferencesManager.LANG_ENGLISH) enBtn.isChecked = true else arBtn.isChecked = true
        langGroup.setOnCheckedChangeListener { _, checkedId ->
            val code = if (checkedId == 102) PreferencesManager.LANG_ENGLISH else PreferencesManager.LANG_ARABIC
            prefs.defaultLanguage = code
            prefs.activeLanguage = code
        }
        langCol.addView(langGroup)
        langCard.addView(langCol)
        contentContainer.addView(langCard)

        // App UI language selector (System / Arabic / English)
        val uiCard = makeCard(10)
        val uiCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        uiCol.addView(TextView(this).apply {
            text = getString(R.string.pref_app_language)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
        })
        val uiGroup = RadioGroup(this)
        val sysRb = RadioButton(this).apply { text = getString(R.string.lang_system); id = 201 }
        val arRb = RadioButton(this).apply { text = getString(R.string.lang_arabic); id = 202 }
        val enRb = RadioButton(this).apply { text = getString(R.string.lang_english); id = 203 }
        uiGroup.addView(sysRb)
        uiGroup.addView(arRb)
        uiGroup.addView(enRb)
        when (prefs.appLocale) {
            "ar" -> arRb.isChecked = true
            "en" -> enRb.isChecked = true
            else -> sysRb.isChecked = true
        }
        uiGroup.setOnCheckedChangeListener { _, checkedId ->
            val newLocale = when (checkedId) {
                202 -> "ar"
                203 -> "en"
                else -> "system"
            }
            if (newLocale != prefs.appLocale) {
                prefs.appLocale = newLocale
                val restart = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(restart)
                finish()
            }
        }
        uiCol.addView(uiGroup)
        uiCard.addView(uiCol)
        contentContainer.addView(uiCard)
    }
}
