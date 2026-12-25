package com.qalam.keyboard.settings

import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.qalam.keyboard.R
import com.qalam.keyboard.extra_keys.ExtraKeyItem
import com.qalam.keyboard.extra_keys.ExtraKeyType
import java.util.UUID

class ExtraKeysSettingsActivity : BaseSettingsActivity() {
    private lateinit var keysListContainer: LinearLayout
    private var currentKeys: MutableList<ExtraKeyItem> = mutableListOf()

    override fun getScreenTitle(): String = getString(R.string.title_extra_keys_settings)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        addSwitchCard(
            title = getString(R.string.pref_extra_keys_enabled),
            subtitle = getString(R.string.pref_extra_keys_desc),
            initialChecked = prefs.extraKeysRowEnabled
        ) { prefs.extraKeysRowEnabled = it }

        // Customize caret key output
        val caretCard = makeCard(10)
        val caretRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        val caretLayout = TextInputLayout(this).apply {
            hint = getString(R.string.pref_caret_value)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
        }
        val caretInput = TextInputEditText(this).apply {
            setText(prefs.caretKeyValue)
        }
        caretLayout.addView(caretInput)
        val saveCaretBtn = MaterialButton(this).apply {
            text = getString(R.string.action_save)
            setOnClickListener {
                prefs.caretKeyValue = caretInput.text?.toString().orEmpty()
                loadAndRenderKeys()
            }
        }
        caretRow.addView(caretLayout)
        caretRow.addView(saveCaretBtn)
        caretCard.addView(caretRow)
        contentContainer.addView(caretCard)

        // Add & Restore buttons
        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        val addKeyBtn = MaterialButton(this).apply {
            text = getString(R.string.btn_add_custom_key)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(4)
            }
            setOnClickListener { showAddCustomKeyDialog() }
        }
        val resetBtn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = getString(R.string.btn_restore_defaults)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(4)
            }
            setOnClickListener {
                prefs.resetExtraKeysToDefault()
                caretInput.setText(prefs.caretKeyValue)
                loadAndRenderKeys()
            }
        }
        btnRow.addView(addKeyBtn)
        btnRow.addView(resetBtn)
        contentContainer.addView(btnRow)

        keysListContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        contentContainer.addView(keysListContainer)

        addInfoCard(body = getString(R.string.extra_keys_compat_note))

        loadAndRenderKeys()
    }

    private fun loadAndRenderKeys() {
        currentKeys = prefs.getExtraKeys().toMutableList()
        renderKeys()
    }

    private fun renderKeys() {
        keysListContainer.removeAllViews()
        currentKeys.forEachIndexed { index, item ->
            val card = makeCard(6)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(10), dp(10), dp(10))
            }
            val labelCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            labelCol.addView(TextView(this).apply {
                text = if (item.type == ExtraKeyType.CARET) prefs.caretKeyValue else item.label
                textSize = 15.5f
                setTypeface(null, Typeface.BOLD)
            })
            labelCol.addView(TextView(this).apply {
                text = item.type.name
                textSize = 11.5f
                alpha = 0.65f
            })
            row.addView(labelCol)

            fun addMoveBtn(text: String, onClick: () -> Unit) {
                row.addView(TextView(this).apply {
                    this.text = text
                    textSize = 16f
                    setTypeface(null, Typeface.BOLD)
                    setPadding(dp(10), dp(6), dp(10), dp(6))
                    setOnClickListener { onClick() }
                })
            }

            if (index > 0) {
                addMoveBtn("↑") {
                    val tmp = currentKeys[index]
                    currentKeys[index] = currentKeys[index - 1]
                    currentKeys[index - 1] = tmp
                    prefs.saveExtraKeys(currentKeys)
                    renderKeys()
                }
            }
            if (index < currentKeys.size - 1) {
                addMoveBtn("↓") {
                    val tmp = currentKeys[index]
                    currentKeys[index] = currentKeys[index + 1]
                    currentKeys[index + 1] = tmp
                    prefs.saveExtraKeys(currentKeys)
                    renderKeys()
                }
            }
            addMoveBtn("✕") {
                currentKeys.removeAt(index)
                prefs.saveExtraKeys(currentKeys)
                renderKeys()
            }

            card.addView(row)
            keysListContainer.addView(card)
        }
    }

    private fun showAddCustomKeyDialog() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(8))
        }
        val labelInput = EditText(this).apply {
            hint = getString(R.string.dialog_key_label_hint)
        }
        val valueInput = EditText(this).apply {
            hint = getString(R.string.dialog_key_value_hint)
        }
        container.addView(labelInput)
        container.addView(valueInput)

        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_add_key_title)
            .setView(container)
            .setPositiveButton(R.string.action_add) { _, _ ->
                val label = labelInput.text?.toString()?.trim().orEmpty()
                val value = valueInput.text?.toString().orEmpty().ifEmpty { label }
                if (label.isEmpty()) return@setPositiveButton
                currentKeys.add(
                    ExtraKeyItem(
                        id = "custom_${UUID.randomUUID().toString().take(8)}",
                        type = ExtraKeyType.CUSTOM_TEXT,
                        label = label,
                        value = value
                    )
                )
                prefs.saveExtraKeys(currentKeys)
                renderKeys()
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }
}
