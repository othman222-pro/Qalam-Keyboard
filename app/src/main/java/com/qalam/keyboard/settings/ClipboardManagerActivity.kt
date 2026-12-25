package com.qalam.keyboard.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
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
import com.qalam.keyboard.clipboard.ClipboardItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ClipboardManagerActivity : BaseSettingsActivity() {
    private var allItems: List<ClipboardItem> = emptyList()
    private var searchQuery: String = ""
    private var multiSelectMode: Boolean = false
    private val selectedIds = LinkedHashSet<Long>()

    private lateinit var listContainer: LinearLayout
    private lateinit var deleteSelectedBtn: MaterialButton
    private lateinit var multiSelectBtn: MaterialButton

    override fun getScreenTitle(): String = getString(R.string.title_clipboard_manager)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Search box
        val searchLayout = TextInputLayout(this).apply {
            hint = getString(R.string.search_clipboard_hint)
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
                renderList()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        searchLayout.addView(searchInput)
        contentContainer.addView(searchLayout)

        // Action row 1: Add | Multi-select | Delete selected
        val actionsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        }
        val addBtn = MaterialButton(this).apply {
            text = getString(R.string.action_add)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(4)
            }
            setOnClickListener { showAddOrEditDialog(null) }
        }
        multiSelectBtn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = getString(R.string.action_multi_select)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(4)
            }
            setOnClickListener {
                multiSelectMode = !multiSelectMode
                if (!multiSelectMode) selectedIds.clear()
                updateSelectionButtons()
                renderList()
            }
        }
        actionsRow.addView(addBtn)
        actionsRow.addView(multiSelectBtn)
        contentContainer.addView(actionsRow)

        deleteSelectedBtn = MaterialButton(this).apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
            setOnClickListener {
                val ids = selectedIds.toList()
                lifecycleScope.launch(Dispatchers.IO) {
                    app.clipboardRepository.deleteItems(ids)
                    withContext(Dispatchers.Main) {
                        selectedIds.clear()
                        multiSelectMode = false
                        updateSelectionButtons()
                        Toast.makeText(this@ClipboardManagerActivity, R.string.toast_deleted, Toast.LENGTH_SHORT).show()
                        loadItems()
                    }
                }
            }
        }
        contentContainer.addView(deleteSelectedBtn)

        // Action row 2: Clear Unpinned | Clear All
        val clearRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        val clearUnpinnedBtn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = getString(R.string.action_clear_unpinned)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(4)
            }
            setOnClickListener {
                AlertDialog.Builder(this@ClipboardManagerActivity)
                    .setTitle(R.string.confirm_clear_unpinned_title)
                    .setMessage(R.string.confirm_clear_unpinned_msg)
                    .setPositiveButton(R.string.action_delete) { _, _ ->
                        lifecycleScope.launch(Dispatchers.IO) {
                            app.clipboardRepository.clearUnpinned()
                            withContext(Dispatchers.Main) { loadItems() }
                        }
                    }
                    .setNegativeButton(R.string.action_cancel, null)
                    .show()
            }
        }
        val clearAllBtn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = getString(R.string.action_clear_all)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(4)
            }
            setOnClickListener {
                AlertDialog.Builder(this@ClipboardManagerActivity)
                    .setTitle(R.string.confirm_clear_all_title)
                    .setMessage(R.string.confirm_clear_all_msg)
                    .setPositiveButton(R.string.action_delete) { _, _ ->
                        lifecycleScope.launch(Dispatchers.IO) {
                            app.clipboardRepository.clearAll()
                            withContext(Dispatchers.Main) { loadItems() }
                        }
                    }
                    .setNegativeButton(R.string.action_cancel, null)
                    .show()
            }
        }
        clearRow.addView(clearUnpinnedBtn)
        clearRow.addView(clearAllBtn)
        contentContainer.addView(clearRow)

        listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        contentContainer.addView(listContainer)
    }

    override fun onResume() {
        super.onResume()
        loadItems()
    }

    private fun loadItems() {
        lifecycleScope.launch {
            allItems = withContext(Dispatchers.IO) {
                app.clipboardRepository.applyRetentionCleanup(
                    maxUnpinned = prefs.clipboardMaxUnpinned,
                    retentionHours = prefs.clipboardRetentionHours
                )
                app.clipboardRepository.getAllItems()
            }
            renderList()
        }
    }

    private fun updateSelectionButtons() {
        if (multiSelectMode && selectedIds.isNotEmpty()) {
            deleteSelectedBtn.visibility = View.VISIBLE
            deleteSelectedBtn.text = getString(R.string.action_delete_selected, selectedIds.size)
        } else {
            deleteSelectedBtn.visibility = View.GONE
        }
    }

    private fun renderList() {
        listContainer.removeAllViews()
        val filtered = if (searchQuery.isBlank()) {
            allItems
        } else {
            allItems.filter {
                it.text.contains(searchQuery, ignoreCase = true) ||
                    it.contentType.name.contains(searchQuery, ignoreCase = true)
            }
        }

        if (filtered.isEmpty()) {
            listContainer.addView(TextView(this).apply {
                text = getString(R.string.clipboard_empty)
                gravity = Gravity.CENTER
                alpha = 0.7f
                setPadding(dp(16), dp(24), dp(16), dp(24))
            })
            return
        }

        val pinned = filtered.filter { it.isPinned }
        val unpinned = filtered.filter { !it.isPinned }

        if (pinned.isNotEmpty()) {
            listContainer.addView(makeHeader(getString(R.string.section_pinned)))
            pinned.forEachIndexed { idx, item ->
                listContainer.addView(makeItemCard(item, idx, pinned.size))
            }
        }
        if (unpinned.isNotEmpty()) {
            listContainer.addView(makeHeader(getString(R.string.section_recent)))
            unpinned.forEachIndexed { idx, item ->
                listContainer.addView(makeItemCard(item, idx, unpinned.size))
            }
        }
    }

    private fun makeHeader(title: String): TextView {
        return TextView(this).apply {
            text = title
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            alpha = 0.72f
            setPadding(dp(4), dp(10), dp(4), dp(6))
        }
    }

    private fun makeItemCard(item: ClipboardItem, indexInSection: Int, sectionSize: Int): View {
        val card = makeCard(8)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(10))
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        if (multiSelectMode) {
            val cb = CheckBox(this).apply {
                isChecked = selectedIds.contains(item.id)
                setOnCheckedChangeListener { _, checked ->
                    if (checked) selectedIds.add(item.id) else selectedIds.remove(item.id)
                    updateSelectionButtons()
                }
            }
            topRow.addView(cb)
        }

        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val prefix = when {
            item.mediaUri != null -> "📎 "
            item.isPinned -> "📌 "
            else -> ""
        }
        textCol.addView(TextView(this).apply {
            text = "$prefix${item.text}"
            textSize = 14.5f
            maxLines = 5
        })
        val timeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(item.createdAt))
        textCol.addView(TextView(this).apply {
            text = "${item.contentType.name} • $timeFmt"
            textSize = 11.5f
            alpha = 0.65f
            setPadding(0, dp(3), 0, 0)
        })
        topRow.addView(textCol)
        col.addView(topRow)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }

        fun addMiniAction(label: String, onClick: () -> Unit) {
            val tv = TextView(this).apply {
                text = label
                textSize = 12.5f
                setTypeface(null, Typeface.BOLD)
                setPadding(dp(8), dp(6), dp(8), dp(6))
                setOnClickListener { onClick() }
            }
            btnRow.addView(tv)
        }

        addMiniAction(getString(R.string.action_copy)) {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("qalam", item.text))
            Toast.makeText(this, R.string.toast_copied, Toast.LENGTH_SHORT).show()
        }
        addMiniAction(if (item.isPinned) getString(R.string.action_unpin) else getString(R.string.action_pin)) {
            lifecycleScope.launch(Dispatchers.IO) {
                app.clipboardRepository.togglePin(item.id)
                withContext(Dispatchers.Main) { loadItems() }
            }
        }
        addMiniAction(getString(R.string.action_edit)) {
            showAddOrEditDialog(item)
        }
        if (item.isPinned && indexInSection > 0) {
            addMiniAction("↑") {
                lifecycleScope.launch(Dispatchers.IO) {
                    app.clipboardRepository.movePinnedItem(item.id, moveUp = true)
                    withContext(Dispatchers.Main) { loadItems() }
                }
            }
        }
        if (item.isPinned && indexInSection < sectionSize - 1) {
            addMiniAction("↓") {
                lifecycleScope.launch(Dispatchers.IO) {
                    app.clipboardRepository.movePinnedItem(item.id, moveUp = false)
                    withContext(Dispatchers.Main) { loadItems() }
                }
            }
        }
        addMiniAction(getString(R.string.action_delete)) {
            lifecycleScope.launch(Dispatchers.IO) {
                app.clipboardRepository.deleteItem(item.id)
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ClipboardManagerActivity, R.string.toast_deleted, Toast.LENGTH_SHORT).show()
                    loadItems()
                }
            }
        }

        col.addView(btnRow)
        card.addView(col)
        return card
    }

    private fun showAddOrEditDialog(existing: ClipboardItem?) {
        val input = EditText(this).apply {
            hint = getString(R.string.dialog_text_hint)
            setText(existing?.text.orEmpty())
            minLines = 3
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        AlertDialog.Builder(this)
            .setTitle(if (existing == null) R.string.dialog_add_clip_title else R.string.dialog_edit_clip_title)
            .setView(input)
            .setPositiveButton(R.string.action_save) { _, _ ->
                val text = input.text?.toString().orEmpty()
                if (text.isBlank()) return@setPositiveButton
                lifecycleScope.launch(Dispatchers.IO) {
                    if (existing == null) {
                        app.clipboardRepository.saveItem(
                            text = text,
                            maxUnpinned = prefs.clipboardMaxUnpinned,
                            retentionHours = prefs.clipboardRetentionHours
                        )
                    } else {
                        app.clipboardRepository.editItemText(existing.id, text)
                    }
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@ClipboardManagerActivity, R.string.toast_saved, Toast.LENGTH_SHORT).show()
                        loadItems()
                    }
                }
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }
}
