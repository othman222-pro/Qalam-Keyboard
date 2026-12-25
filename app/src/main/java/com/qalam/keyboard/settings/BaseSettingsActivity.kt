package com.qalam.keyboard.settings

import android.content.Context
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.card.MaterialCardView
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import com.qalam.keyboard.QalamApplication
import com.qalam.keyboard.common.PreferencesManager
import com.qalam.keyboard.themes.QalamTheme
import java.util.Locale

abstract class BaseSettingsActivity : AppCompatActivity() {
    protected lateinit var app: QalamApplication
    protected lateinit var prefs: PreferencesManager
    protected lateinit var contentContainer: LinearLayout

    override fun attachBaseContext(newBase: Context) {
        val prefs = PreferencesManager(newBase)
        val localeCode = prefs.appLocale
        val localized = if (localeCode == "ar" || localeCode == "en") {
            val locale = Locale(localeCode)
            Locale.setDefault(locale)
            val config = Configuration(newBase.resources.configuration)
            config.setLocale(locale)
            config.setLayoutDirection(locale)
            newBase.createConfigurationContext(config)
        } else {
            newBase
        }
        super.attachBaseContext(localized)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        app = application as QalamApplication
        prefs = app.preferences
        QalamTheme.applyAppTheme(prefs.themeMode)
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            fitsSystemWindows = true
        }

        val toolbar = MaterialToolbar(this).apply {
            title = getScreenTitle()
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        if (showBackButton()) {
            setSupportActionBar(toolbar)
            supportActionBar?.setDisplayHomeAsUpEnabled(true)
            toolbar.setNavigationOnClickListener { finish() }
        }
        root.addView(toolbar)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        contentContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(24))
        }
        scroll.addView(contentContainer)
        root.addView(scroll)

        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    protected abstract fun getScreenTitle(): String
    protected open fun showBackButton(): Boolean = true

    protected fun makeCard(marginBottomDp: Int = 10): MaterialCardView {
        return MaterialCardView(this).apply {
            radius = dp(16).toFloat()
            cardElevation = dp(1).toFloat()
            strokeWidth = dp(1)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(marginBottomDp)
            }
        }
    }

    protected fun addSectionHeader(title: String) {
        val tv = TextView(this).apply {
            text = title
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            alpha = 0.72f
            setPadding(dp(4), dp(12), dp(4), dp(6))
        }
        contentContainer.addView(tv)
    }

    protected fun addNavCard(title: String, subtitle: String, iconEmoji: String, onClick: () -> Unit) {
        val card = makeCard(8).apply {
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val icon = TextView(this).apply {
            text = iconEmoji
            textSize = 20f
            setPadding(0, 0, dp(14), 0)
        }
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        texts.addView(TextView(this).apply {
            text = title
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
        })
        texts.addView(TextView(this).apply {
            text = subtitle
            textSize = 13f
            alpha = 0.72f
        })
        val chevron = TextView(this).apply {
            text = "›"
            textSize = 22f
            alpha = 0.5f
            setPadding(dp(8), 0, 0, 0)
        }
        row.addView(icon)
        row.addView(texts)
        row.addView(chevron)
        card.addView(row)
        contentContainer.addView(card)
    }

    protected fun addSwitchCard(
        title: String,
        subtitle: String? = null,
        initialChecked: Boolean,
        onCheckedChange: (Boolean) -> Unit
    ): MaterialSwitch {
        val card = makeCard(8)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setPadding(0, 0, dp(12), 0)
        }
        texts.addView(TextView(this).apply {
            text = title
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
        })
        if (!subtitle.isNullOrBlank()) {
            texts.addView(TextView(this).apply {
                text = subtitle
                textSize = 12.5f
                alpha = 0.72f
            })
        }
        val sw = MaterialSwitch(this).apply {
            isChecked = initialChecked
            setOnCheckedChangeListener { _, checked -> onCheckedChange(checked) }
        }
        row.addView(texts)
        row.addView(sw)
        card.addView(row)
        card.setOnClickListener { sw.toggle() }
        contentContainer.addView(card)
        return sw
    }

    protected fun addSliderCard(
        title: String,
        valueFrom: Float,
        valueTo: Float,
        stepSize: Float,
        initialValue: Float,
        formatter: (Float) -> String,
        onValueChanged: (Float) -> Unit
    ) {
        val card = makeCard(8)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(10))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleTv = TextView(this).apply {
            text = title
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val valueTv = TextView(this).apply {
            text = formatter(initialValue)
            textSize = 14f
            alpha = 0.8f
        }
        header.addView(titleTv)
        header.addView(valueTv)

        val slider = Slider(this).apply {
            this.valueFrom = valueFrom
            this.valueTo = valueTo
            this.stepSize = stepSize
            this.value = initialValue.coerceIn(valueFrom, valueTo)
            addOnChangeListener { _, v, _ ->
                valueTv.text = formatter(v)
                onValueChanged(v)
            }
        }
        col.addView(header)
        col.addView(slider)
        card.addView(col)
        contentContainer.addView(card)
    }

    protected fun addInfoCard(title: String? = null, body: String): TextView {
        val card = makeCard(10)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        if (!title.isNullOrBlank()) {
            col.addView(TextView(this).apply {
                text = title
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setPadding(0, 0, 0, dp(6))
            })
        }
        val bodyTv = TextView(this).apply {
            text = body
            textSize = 13.5f
            alpha = 0.85f
            setLineSpacing(dp(2).toFloat(), 1.15f)
        }
        col.addView(bodyTv)
        card.addView(col)
        contentContainer.addView(card)
        return bodyTv
    }

    protected fun roundedDrawable(color: Int, radiusDp: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
        }
    }

    protected fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }
}
