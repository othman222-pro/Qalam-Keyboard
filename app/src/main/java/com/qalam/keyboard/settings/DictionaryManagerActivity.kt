package com.qalam.keyboard.settings

import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.qalam.keyboard.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DictionaryManagerActivity : BaseSettingsActivity() {
    private lateinit var infoContainer: LinearLayout
    private lateinit var resultsContainer: LinearLayout

    override fun getScreenTitle(): String = getString(R.string.title_dictionary_manager)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        addInfoCard(body = getString(R.string.dict_offline_badge))

        infoContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        contentContainer.addView(infoContainer)

        val searchLayout = TextInputLayout(this).apply {
            hint = getString(R.string.dict_search_hint)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
                bottomMargin = dp(8)
            }
        }
        val searchInput = TextInputEditText(this)
        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                runPrefixLookup(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        searchLayout.addView(searchInput)
        contentContainer.addView(searchLayout)

        resultsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        contentContainer.addView(resultsContainer)

        lifecycleScope.launch {
            app.dictionaryRepository.ensureLoaded()
            renderDictionaryCards()
        }
    }

    private fun renderDictionaryCards() {
        infoContainer.removeAllViews()
        for (dict in app.dictionaryRepository.getDictionariesInfo()) {
            val card = makeCard(10)
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(14), dp(16), dp(14))
            }
            col.addView(TextView(this).apply {
                text = dict.displayName
                textSize = 15.5f
                setTypeface(null, Typeface.BOLD)
            })
            col.addView(TextView(this).apply {
                text = getString(R.string.dict_words_count, dict.wordCount)
                textSize = 13.5f
                setPadding(0, dp(4), 0, dp(2))
            })
            col.addView(TextView(this).apply {
                text = getString(R.string.dict_source_label, dict.sourceName)
                textSize = 12f
                alpha = 0.78f
            })
            col.addView(TextView(this).apply {
                text = getString(R.string.dict_license_label, dict.license)
                textSize = 12f
                alpha = 0.78f
            })
            card.addView(col)
            infoContainer.addView(card)
        }
    }

    private fun runPrefixLookup(query: String) {
        resultsContainer.removeAllViews()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return

        lifecycleScope.launch {
            val matches = withContext(Dispatchers.IO) {
                app.predictionEngine.suggestForPrefix(trimmed, prefs.activeLanguage, limit = 10)
            }
            if (matches.isEmpty()) {
                resultsContainer.addView(TextView(this@DictionaryManagerActivity).apply {
                    text = getString(R.string.dict_no_matches)
                    alpha = 0.7f
                    setPadding(dp(8), dp(8), dp(8), dp(8))
                })
                return@launch
            }
            val joined = matches.joinToString("  •  ") { it.text }
            val card = makeCard(8)
            val tv = TextView(this@DictionaryManagerActivity).apply {
                text = joined
                textSize = 15f
                setPadding(dp(16), dp(14), dp(16), dp(14))
            }
            card.addView(tv)
            resultsContainer.addView(card)
        }
    }
}
