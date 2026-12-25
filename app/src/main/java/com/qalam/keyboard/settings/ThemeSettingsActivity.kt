package com.qalam.keyboard.settings

import android.graphics.Typeface
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import com.qalam.keyboard.R
import com.qalam.keyboard.themes.AppThemeMode
import com.qalam.keyboard.themes.QalamTheme

class ThemeSettingsActivity : BaseSettingsActivity() {
    override fun getScreenTitle(): String = getString(R.string.title_theme_settings)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val card = makeCard(10)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        col.addView(TextView(this).apply {
            text = getString(R.string.title_theme_settings)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, dp(6))
        })

        val group = RadioGroup(this)
        val options = listOf(
            AppThemeMode.SYSTEM to R.string.theme_system,
            AppThemeMode.LIGHT to R.string.theme_light,
            AppThemeMode.DARK to R.string.theme_dark,
            AppThemeMode.OLED to R.string.theme_oled
        )
        val current = prefs.themeMode
        options.forEachIndexed { idx, (mode, labelRes) ->
            val rb = RadioButton(this).apply {
                id = 300 + idx
                text = getString(labelRes)
                isChecked = mode == current
                tag = mode
                setPadding(dp(4), dp(8), dp(4), dp(8))
            }
            group.addView(rb)
        }
        group.setOnCheckedChangeListener { rg, checkedId ->
            val selected = rg.findViewById<RadioButton>(checkedId)?.tag as? AppThemeMode ?: return@setOnCheckedChangeListener
            if (selected != prefs.themeMode) {
                prefs.themeMode = selected
                QalamTheme.applyAppTheme(selected)
                recreate()
            }
        }
        col.addView(group)
        card.addView(col)
        contentContainer.addView(card)

        addInfoCard(body = getString(R.string.theme_preview_label))
    }
}
