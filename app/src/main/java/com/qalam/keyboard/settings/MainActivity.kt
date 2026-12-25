package com.qalam.keyboard.settings

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.qalam.keyboard.R

class MainActivity : BaseSettingsActivity() {

    private lateinit var enabledStatusTv: TextView
    private lateinit var activeStatusTv: TextView

    override fun getScreenTitle(): String = getString(R.string.app_name)
    override fun showBackButton(): Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Hero status & setup card
        val heroCard = makeCard(12)
        val heroCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }
        heroCol.addView(TextView(this).apply {
            text = getString(R.string.dashboard_subtitle)
            textSize = 14f
            alpha = 0.78f
            setPadding(0, 0, 0, dp(10))
        })

        enabledStatusTv = TextView(this).apply {
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(2), 0, dp(2))
        }
        activeStatusTv = TextView(this).apply {
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(2), 0, dp(12))
        }
        heroCol.addView(enabledStatusTv)
        heroCol.addView(activeStatusTv)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val enableBtn = MaterialButton(this).apply {
            text = getString(R.string.btn_enable_keyboard)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
        }
        val selectBtn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = getString(R.string.btn_select_keyboard)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(6)
            }
            setOnClickListener {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showInputMethodPicker()
            }
        }
        btnRow.addView(enableBtn)
        btnRow.addView(selectBtn)
        heroCol.addView(btnRow)
        heroCard.addView(heroCol)
        contentContainer.addView(heroCard)

        // Live test input field
        val testCard = makeCard(12)
        val testCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val inputLayout = TextInputLayout(this).apply {
            hint = getString(R.string.test_input_hint)
        }
        inputLayout.addView(TextInputEditText(this))
        testCol.addView(inputLayout)
        testCard.addView(testCol)
        contentContainer.addView(testCard)

        addSectionHeader(getString(R.string.nav_section_settings))

        addNavCard(
            getString(R.string.title_keyboard_settings),
            getString(R.string.desc_keyboard_settings),
            "⌨"
        ) { startActivity(Intent(this, KeyboardSettingsActivity::class.java)) }

        addNavCard(
            getString(R.string.title_clipboard_manager),
            getString(R.string.desc_clipboard_manager),
            "📋"
        ) { startActivity(Intent(this, ClipboardManagerActivity::class.java)) }

        addNavCard(
            getString(R.string.title_dictionary_manager),
            getString(R.string.desc_dictionary_manager),
            "📚"
        ) { startActivity(Intent(this, DictionaryManagerActivity::class.java)) }

        addNavCard(
            getString(R.string.title_personal_vocabulary),
            getString(R.string.desc_personal_vocabulary),
            "✨"
        ) { startActivity(Intent(this, PersonalVocabularyActivity::class.java)) }

        addNavCard(
            getString(R.string.title_prediction_settings),
            getString(R.string.desc_prediction_settings),
            "🧠"
        ) { startActivity(Intent(this, PredictionSettingsActivity::class.java)) }

        addNavCard(
            getString(R.string.title_extra_keys_settings),
            getString(R.string.desc_extra_keys_settings),
            "⌥"
        ) { startActivity(Intent(this, ExtraKeysSettingsActivity::class.java)) }

        addNavCard(
            getString(R.string.title_theme_settings),
            getString(R.string.desc_theme_settings),
            "🎨"
        ) { startActivity(Intent(this, ThemeSettingsActivity::class.java)) }

        addNavCard(
            getString(R.string.title_privacy_settings),
            getString(R.string.desc_privacy_settings),
            "🔒"
        ) { startActivity(Intent(this, PrivacySettingsActivity::class.java)) }

        addNavCard(
            getString(R.string.title_about),
            getString(R.string.desc_about),
            "ℹ"
        ) { startActivity(Intent(this, AboutActivity::class.java)) }
    }

    override fun onResume() {
        super.onResume()
        updateKeyboardStatus()
    }

    private fun updateKeyboardStatus() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val enabled = imm?.enabledInputMethodList?.any { it.packageName == packageName } == true
        val defaultIme = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty()
        val active = defaultIme.contains(packageName)

        enabledStatusTv.text = if (enabled) {
            "✓ ${getString(R.string.status_enabled)}"
        } else {
            "• ${getString(R.string.status_not_enabled)}"
        }
        activeStatusTv.text = if (active) {
            "✓ ${getString(R.string.status_active)}"
        } else {
            "• ${getString(R.string.status_not_active)}"
        }
    }
}
