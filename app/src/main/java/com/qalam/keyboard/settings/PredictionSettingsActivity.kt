package com.qalam.keyboard.settings

import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.qalam.keyboard.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PredictionSettingsActivity : BaseSettingsActivity() {
    override fun getScreenTitle(): String = getString(R.string.title_prediction_settings)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        addSwitchCard(
            title = getString(R.string.pref_suggestions_enabled),
            initialChecked = prefs.suggestionsEnabled
        ) { prefs.suggestionsEnabled = it }

        addSwitchCard(
            title = getString(R.string.pref_next_word_enabled),
            initialChecked = prefs.nextWordPredictionEnabled
        ) { prefs.nextWordPredictionEnabled = it }

        addSwitchCard(
            title = getString(R.string.pref_autocorrect_enabled),
            initialChecked = prefs.autocorrectEnabled
        ) { prefs.autocorrectEnabled = it }

        addSwitchCard(
            title = getString(R.string.pref_learning_enabled),
            initialChecked = prefs.learningEnabled
        ) { prefs.learningEnabled = it }

        val clearBtn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = getString(R.string.vocab_clear_all)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
                bottomMargin = dp(12)
            }
            setOnClickListener {
                AlertDialog.Builder(this@PredictionSettingsActivity)
                    .setTitle(R.string.vocab_clear_confirm_title)
                    .setMessage(R.string.vocab_clear_confirm_msg)
                    .setPositiveButton(R.string.action_delete) { _, _ ->
                        lifecycleScope.launch(Dispatchers.IO) {
                            app.learningRepository.clearLearnedVocabulary()
                        }
                    }
                    .setNegativeButton(R.string.action_cancel, null)
                    .show()
            }
        }
        contentContainer.addView(clearBtn)

        addInfoCard(body = getString(R.string.pred_protection_note))
    }
}
