package com.qalam.keyboard.settings

import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.qalam.keyboard.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PrivacySettingsActivity : BaseSettingsActivity() {
    override fun getScreenTitle(): String = getString(R.string.title_privacy_settings)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        addSwitchCard(
            title = getString(R.string.pref_clipboard_history_enabled),
            initialChecked = prefs.clipboardHistoryEnabled
        ) { prefs.clipboardHistoryEnabled = it }

        addSliderCard(
            title = getString(R.string.pref_clipboard_max_unpinned),
            valueFrom = 10f,
            valueTo = 150f,
            stepSize = 5f,
            initialValue = prefs.clipboardMaxUnpinned.toFloat(),
            formatter = { "${it.toInt()}" }
        ) { prefs.clipboardMaxUnpinned = it.toInt() }

        addSliderCard(
            title = getString(R.string.pref_clipboard_retention_hours),
            valueFrom = 12f,
            valueTo = 168f,
            stepSize = 6f,
            initialValue = prefs.clipboardRetentionHours.toFloat(),
            formatter = { "${it.toInt()} h" }
        ) { prefs.clipboardRetentionHours = it.toInt() }

        val cleanupBtn = MaterialButton(this).apply {
            text = getString(R.string.btn_run_cleanup_now)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
            setOnClickListener {
                lifecycleScope.launch {
                    val deleted = withContext(Dispatchers.IO) {
                        app.clipboardRepository.applyRetentionCleanup(
                            maxUnpinned = prefs.clipboardMaxUnpinned,
                            retentionHours = prefs.clipboardRetentionHours
                        )
                    }
                    Toast.makeText(
                        this@PrivacySettingsActivity,
                        getString(R.string.toast_cleanup_result, deleted),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        contentContainer.addView(cleanupBtn)

        val clearUnpinnedBtn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = getString(R.string.action_clear_unpinned)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
            setOnClickListener {
                AlertDialog.Builder(this@PrivacySettingsActivity)
                    .setTitle(R.string.confirm_clear_unpinned_title)
                    .setMessage(R.string.confirm_clear_unpinned_msg)
                    .setPositiveButton(R.string.action_delete) { _, _ ->
                        lifecycleScope.launch(Dispatchers.IO) {
                            app.clipboardRepository.clearUnpinned()
                        }
                    }
                    .setNegativeButton(R.string.action_cancel, null)
                    .show()
            }
        }
        contentContainer.addView(clearUnpinnedBtn)

        val clearAllBtn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = getString(R.string.action_clear_all)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
            setOnClickListener {
                AlertDialog.Builder(this@PrivacySettingsActivity)
                    .setTitle(R.string.confirm_clear_all_title)
                    .setMessage(R.string.confirm_clear_all_msg)
                    .setPositiveButton(R.string.action_delete) { _, _ ->
                        lifecycleScope.launch(Dispatchers.IO) {
                            app.clipboardRepository.clearAll()
                        }
                    }
                    .setNegativeButton(R.string.action_cancel, null)
                    .show()
            }
        }
        contentContainer.addView(clearAllBtn)

        val clearVocabBtn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = getString(R.string.vocab_clear_all)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
            setOnClickListener {
                AlertDialog.Builder(this@PrivacySettingsActivity)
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
        contentContainer.addView(clearVocabBtn)

        addInfoCard(title = getString(R.string.title_privacy_settings), body = getString(R.string.privacy_policy_summary))
    }
}
