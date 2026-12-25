package com.qalam.keyboard.settings

import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.qalam.keyboard.R
import com.qalam.keyboard.common.ArabicNormalizer
import com.qalam.keyboard.database.PersonalWordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PersonalVocabularyActivity : BaseSettingsActivity() {
    private var allWords: List<PersonalWordEntity> = emptyList()
    private var searchQuery: String = ""
    private lateinit var listContainer: LinearLayout

    override fun getScreenTitle(): String = getString(R.string.title_personal_vocabulary)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val searchLayout = TextInputLayout(this).apply {
            hint = getString(R.string.vocab_search_hint)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        val searchInput = TextInputEditText(this)
        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                searchQuery = s?.toString().orEmpty()
                renderWords()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        searchLayout.addView(searchInput)
        contentContainer.addView(searchLayout)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        val addBtn = MaterialButton(this).apply {
            text = getString(R.string.action_add)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(4)
            }
            setOnClickListener { showAddOrEditDialog(null) }
        }
        val clearBtn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = getString(R.string.vocab_clear_all)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(4)
            }
            setOnClickListener {
                AlertDialog.Builder(this@PersonalVocabularyActivity)
                    .setTitle(R.string.vocab_clear_confirm_title)
                    .setMessage(R.string.vocab_clear_confirm_msg)
                    .setPositiveButton(R.string.action_delete) { _, _ ->
                        lifecycleScope.launch(Dispatchers.IO) {
                            app.learningRepository.clearLearnedVocabulary()
                            withContext(Dispatchers.Main) { loadWords() }
                        }
                    }
                    .setNegativeButton(R.string.action_cancel, null)
                    .show()
            }
        }
        btnRow.addView(addBtn)
        btnRow.addView(clearBtn)
        contentContainer.addView(btnRow)

        listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        contentContainer.addView(listContainer)
    }

    override fun onResume() {
        super.onResume()
        loadWords()
    }

    private fun loadWords() {
        lifecycleScope.launch {
            allWords = withContext(Dispatchers.IO) { app.learningRepository.getAllWords() }
            renderWords()
        }
    }

    private fun renderWords() {
        listContainer.removeAllViews()
        val filtered = if (searchQuery.isBlank()) {
            allWords
        } else {
            allWords.filter { it.word.contains(searchQuery, ignoreCase = true) }
        }
        if (filtered.isEmpty()) {
            listContainer.addView(TextView(this).apply {
                text = getString(R.string.vocab_empty)
                gravity = Gravity.CENTER
                alpha = 0.7f
                setPadding(dp(16), dp(24), dp(16), dp(24))
            })
            return
        }

        for (item in filtered) {
            val card = makeCard(8)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(12), dp(10), dp(12))
            }
            val texts = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            texts.addView(TextView(this).apply {
                text = (if (item.isPinned) "📌 " else "") + item.word
                textSize = 15.5f
                setTypeface(null, Typeface.BOLD)
            })
            texts.addView(TextView(this).apply {
                text = getString(R.string.vocab_stats, item.frequency, item.language.uppercase())
                textSize = 12f
                alpha = 0.68f
            })
            row.addView(texts)

            fun addAction(label: String, onClick: () -> Unit) {
                row.addView(TextView(this).apply {
                    text = label
                    textSize = 13f
                    setTypeface(null, Typeface.BOLD)
                    setPadding(dp(8), dp(6), dp(8), dp(6))
                    setOnClickListener { onClick() }
                })
            }

            addAction(if (item.isPinned) "📌" else "📍") {
                lifecycleScope.launch(Dispatchers.IO) {
                    app.learningRepository.togglePin(item.id)
                    withContext(Dispatchers.Main) { loadWords() }
                }
            }
            addAction(getString(R.string.action_edit)) { showAddOrEditDialog(item) }
            addAction("✕") {
                lifecycleScope.launch(Dispatchers.IO) {
                    app.learningRepository.deleteWord(item.id)
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@PersonalVocabularyActivity, R.string.toast_deleted, Toast.LENGTH_SHORT).show()
                        loadWords()
                    }
                }
            }
            card.addView(row)
            listContainer.addView(card)
        }
    }

    private fun showAddOrEditDialog(existing: PersonalWordEntity?) {
        val input = EditText(this).apply {
            hint = getString(R.string.dialog_text_hint)
            setText(existing?.word.orEmpty())
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        AlertDialog.Builder(this)
            .setTitle(if (existing == null) R.string.vocab_add_title else R.string.vocab_edit_title)
            .setView(input)
            .setPositiveButton(R.string.action_save) { _, _ ->
                val word = input.text?.toString()?.trim().orEmpty()
                if (word.isEmpty()) return@setPositiveButton
                val lang = if (ArabicNormalizer.isArabicText(word)) "ar" else "en"
                lifecycleScope.launch(Dispatchers.IO) {
                    if (existing == null) {
                        app.learningRepository.addOrUpdateUserWord(word, lang, pinned = true)
                    } else {
                        app.learningRepository.editWord(existing.id, word, lang)
                    }
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@PersonalVocabularyActivity, R.string.toast_saved, Toast.LENGTH_SHORT).show()
                        loadWords()
                    }
                }
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }
}
