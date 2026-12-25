package com.qalam.keyboard.keyboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.qalam.keyboard.QalamApplication
import com.qalam.keyboard.R
import com.qalam.keyboard.clipboard.ClipboardCaptureHelper
import com.qalam.keyboard.clipboard.ClipboardItem
import com.qalam.keyboard.common.ArabicNormalizer
import com.qalam.keyboard.common.InputFieldProfile
import com.qalam.keyboard.common.InputTypeHelper
import com.qalam.keyboard.common.PreferencesManager
import com.qalam.keyboard.extra_keys.ExtraKeyItem
import com.qalam.keyboard.extra_keys.ExtraKeyType
import com.qalam.keyboard.extra_keys.ExtraKeysController
import com.qalam.keyboard.extra_keys.ModifierMode
import com.qalam.keyboard.prediction.AutocorrectUndoState
import com.qalam.keyboard.prediction.Suggestion
import com.qalam.keyboard.settings.ClipboardManagerActivity
import com.qalam.keyboard.settings.MainActivity
import com.qalam.keyboard.themes.AppThemeMode
import com.qalam.keyboard.themes.KeyboardPalette
import com.qalam.keyboard.themes.QalamTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Qalam Keyboard — Full Android InputMethodService.
 * Features Arabic/English/Numbers/Symbols layouts, RTL/LTR support,
 * real-time offline word prediction & personalized learning,
 * persistent extra keys row with Ctrl/Alt modifiers, and an integrated
 * persistent clipboard quick panel.
 */
class QalamInputMethodService : InputMethodService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var app: QalamApplication
    private lateinit var prefs: PreferencesManager
    private lateinit var feedback: KeyboardFeedback
    private val extraKeysController = ExtraKeysController()

    private var language: KeyboardLanguage = KeyboardLanguage.ARABIC
    private var mode: KeyboardMode = KeyboardMode.ALPHA
    private var shiftState: ShiftState = ShiftState.OFF
    private var showingClipboardPanel: Boolean = false

    private var fieldProfile: InputFieldProfile = InputTypeHelper.analyze(null)
    private var currentPalette: KeyboardPalette = QalamTheme.LIGHT_PALETTE
    private var currentSuggestions: List<Suggestion> = emptyList()
    private var lastCommittedWord: String? = null
    private var undoState: AutocorrectUndoState? = null

    private var rootContainer: LinearLayout? = null
    private var toolbarContainer: LinearLayout? = null
    private var suggestionContainer: LinearLayout? = null
    private var extraKeysScroll: HorizontalScrollView? = null
    private var extraKeysRow: LinearLayout? = null
    private var keysContainer: LinearLayout? = null
    private var clipboardPanelContainer: LinearLayout? = null
    private var activePopup: PopupWindow? = null

    private var clipboardManager: ClipboardManager? = null
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        captureClipboardIfAllowed()
    }

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        mainHandler.post {
            refreshThemeAndRender()
        }
    }

    private val backspaceRepeatRunnable = object : Runnable {
        override fun run() {
            performBackspace()
            mainHandler.postDelayed(this, 65L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        app = application as QalamApplication
        prefs = app.preferences
        feedback = KeyboardFeedback(this, prefs)
        language = KeyboardLanguage.fromCode(prefs.activeLanguage)
        currentPalette = QalamTheme.resolvePalette(this, prefs.themeMode)

        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboardManager?.addPrimaryClipChangedListener(clipListener)
        prefs.registerListener(prefsListener)

        serviceScope.launch {
            app.dictionaryRepository.ensureLoaded()
            app.clipboardRepository.applyRetentionCleanup(
                maxUnpinned = prefs.clipboardMaxUnpinned,
                retentionHours = prefs.clipboardRetentionHours
            )
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        dismissPopup()
        clipboardManager?.removePrimaryClipChangedListener(clipListener)
        prefs.unregisterListener(prefsListener)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        rootContainer = root

        toolbarContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(42)
            )
            setPadding(dp(6), dp(2), dp(6), dp(2))
        }
        root.addView(toolbarContainer)

        val suggestionScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(38)
            )
        }
        suggestionContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(2), dp(6), dp(2))
        }
        suggestionScroll.addView(suggestionContainer)
        root.addView(suggestionScroll)

        extraKeysScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(40)
            )
        }
        extraKeysRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(2), dp(4), dp(2))
        }
        extraKeysScroll?.addView(extraKeysRow)
        root.addView(extraKeysScroll)

        keysContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(3), dp(3), dp(3), dp(6))
        }
        root.addView(keysContainer)

        clipboardPanelContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(230)
            )
        }
        root.addView(clipboardPanelContainer)

        refreshThemeAndRender()
        return root
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        fieldProfile = InputTypeHelper.analyze(attribute)
        undoState = null
        lastCommittedWord = null
        if (fieldProfile.isNumeric || fieldProfile.isPhone) {
            mode = KeyboardMode.NUMBERS
        } else if (!restarting) {
            mode = KeyboardMode.ALPHA
        }
        extraKeysController.modifierState.resetAll()
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        fieldProfile = InputTypeHelper.analyze(info)
        showingClipboardPanel = false
        currentPalette = QalamTheme.resolvePalette(this, prefs.themeMode)
        captureClipboardIfAllowed()
        refreshThemeAndRender()
        updateSuggestionsAsync()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        dismissPopup()
        mainHandler.removeCallbacks(backspaceRepeatRunnable)
        super.onFinishInputView(finishingInput)
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(
            oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd
        )
        if (!showingClipboardPanel && prefs.suggestionsEnabled && fieldProfile.allowsLearning) {
            updateSuggestionsAsync()
        }
    }

    override fun onEvaluateFullscreenMode(): Boolean {
        return false
    }

    private fun refreshThemeAndRender() {
        currentPalette = QalamTheme.resolvePalette(this, prefs.themeMode)
        val root = rootContainer ?: return
        root.setBackgroundColor(currentPalette.background)

        renderToolbar()
        renderSuggestions()
        renderExtraKeys()

        if (showingClipboardPanel) {
            keysContainer?.visibility = View.GONE
            clipboardPanelContainer?.visibility = View.VISIBLE
            renderClipboardPanel()
        } else {
            clipboardPanelContainer?.visibility = View.GONE
            keysContainer?.visibility = View.VISIBLE
            renderKeyboardKeys()
        }
    }

    private fun renderToolbar() {
        val bar = toolbarContainer ?: return
        bar.removeAllViews()
        bar.setBackgroundColor(currentPalette.toolbarBackground)

        fun addToolButton(label: String, active: Boolean = false, contentDesc: String, onClick: () -> Unit) {
            val btn = TextView(this).apply {
                text = label
                textSize = 14f
                gravity = Gravity.CENTER
                contentDescription = contentDesc
                setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (active) currentPalette.accentText else currentPalette.specialKeyText)
                background = roundedBg(
                    if (active) currentPalette.accentBackground else currentPalette.specialKeyBackground,
                    dp(8)
                )
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
                setOnClickListener {
                    feedback.onKeyPress(true)
                    onClick()
                }
            }
            bar.addView(btn)
        }

        // Settings button
        addToolButton("⚙", false, getString(R.string.cd_settings)) {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }

        // Clipboard button
        addToolButton(
            label = "📋",
            active = showingClipboardPanel,
            contentDesc = getString(R.string.cd_clipboard)
        ) {
            showingClipboardPanel = !showingClipboardPanel
            refreshThemeAndRender()
        }

        // Persistent extra keys row toggle — placed RIGHT BESIDE the clipboard button
        val extraEnabled = prefs.extraKeysRowEnabled
        addToolButton(
            label = if (extraEnabled) "⌨✓" else "⌨",
            active = extraEnabled,
            contentDesc = getString(R.string.cd_toggle_extra_keys)
        ) {
            prefs.extraKeysRowEnabled = !prefs.extraKeysRowEnabled
            refreshThemeAndRender()
        }

        // Fast language switch
        addToolButton(
            label = if (language == KeyboardLanguage.ARABIC) "EN" else "ع",
            active = false,
            contentDesc = getString(R.string.cd_switch_language)
        ) {
            switchLanguage()
        }

        // Quick theme toggle
        addToolButton(
            label = if (currentPalette.isDark) "☀" else "☾",
            active = false,
            contentDesc = getString(R.string.cd_toggle_theme)
        ) {
            val next = when (prefs.themeMode) {
                AppThemeMode.LIGHT -> AppThemeMode.DARK
                AppThemeMode.DARK -> AppThemeMode.OLED
                AppThemeMode.OLED -> AppThemeMode.LIGHT
                AppThemeMode.SYSTEM -> if (currentPalette.isDark) AppThemeMode.LIGHT else AppThemeMode.DARK
            }
            prefs.themeMode = next
            refreshThemeAndRender()
        }

        // Hide keyboard button
        addToolButton("⌄", false, getString(R.string.cd_hide_keyboard)) {
            requestHideSelf(0)
        }
    }

    private fun renderSuggestions() {
        val bar = suggestionContainer ?: return
        bar.removeAllViews()
        val scroll = bar.parent as? HorizontalScrollView
        scroll?.setBackgroundColor(currentPalette.toolbarBackground)

        if (!prefs.suggestionsEnabled || !fieldProfile.allowsLearning) {
            scroll?.visibility = View.GONE
            return
        }
        scroll?.visibility = View.VISIBLE

        bar.layoutDirection = if (language == KeyboardLanguage.ARABIC) {
            View.LAYOUT_DIRECTION_RTL
        } else {
            View.LAYOUT_DIRECTION_LTR
        }

        // Show undo autocorrect chip if available
        val undo = undoState
        if (undo != null) {
            val undoChip = TextView(this).apply {
                text = "↩ ${undo.originalWord}"
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                setTextColor(currentPalette.accentText)
                background = roundedBg(currentPalette.accentBackground, dp(14))
                setPadding(dp(12), dp(4), dp(12), dp(4))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                ).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
                gravity = Gravity.CENTER
                setOnClickListener {
                    performUndoAutocorrect()
                }
            }
            bar.addView(undoChip)
        }

        if (currentSuggestions.isEmpty()) {
            val hint = TextView(this).apply {
                text = if (language == KeyboardLanguage.ARABIC) "قلم" else "Qalam"
                textSize = 13f
                setTextColor(currentPalette.hintText)
                setPadding(dp(14), dp(4), dp(14), dp(4))
                gravity = Gravity.CENTER
            }
            bar.addView(hint)
            return
        }

        for ((index, suggestion) in currentSuggestions.withIndex()) {
            val isTop = index == 0
            val chip = TextView(this).apply {
                text = suggestion.text
                textSize = 15f
                setTypeface(null, if (isTop) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (isTop) currentPalette.accentText else currentPalette.keyText)
                background = roundedBg(
                    if (isTop) currentPalette.accentBackground else currentPalette.keyBackground,
                    dp(10)
                )
                setPadding(dp(14), dp(4), dp(14), dp(4))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                ).apply {
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                }
                gravity = Gravity.CENTER
                setOnClickListener {
                    feedback.onKeyPress(false)
                    applySuggestion(suggestion)
                }
            }
            bar.addView(chip)
        }
    }

    private fun renderExtraKeys() {
        val scroll = extraKeysScroll ?: return
        val row = extraKeysRow ?: return
        if (!prefs.extraKeysRowEnabled) {
            scroll.visibility = View.GONE
            return
        }
        scroll.visibility = View.VISIBLE
        scroll.setBackgroundColor(currentPalette.extraBarBackground)
        row.removeAllViews()

        val keys: List<ExtraKeyItem> = prefs.getExtraKeys()
        val caretVal = prefs.caretKeyValue
        val modState = extraKeysController.modifierState

        for (item in keys) {
            val modMode = when (item.type) {
                ExtraKeyType.CTRL -> modState.ctrl
                ExtraKeyType.ALT -> modState.alt
                else -> ModifierMode.OFF
            }
            val bgColor = when (modMode) {
                ModifierMode.LOCKED -> currentPalette.modifierLockedBackground
                ModifierMode.ACTIVE -> currentPalette.modifierActiveBackground
                ModifierMode.OFF -> currentPalette.specialKeyBackground
            }
            val textColor = when (modMode) {
                ModifierMode.OFF -> currentPalette.specialKeyText
                else -> currentPalette.accentText
            }
            val displayLabel = when {
                item.type == ExtraKeyType.CARET -> caretVal
                modMode == ModifierMode.LOCKED -> "${item.label}●"
                else -> item.label
            }

            val tv = TextView(this).apply {
                text = displayLabel
                textSize = 13f
                setTypeface(null, if (item.type.isModifier || modMode != ModifierMode.OFF) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(textColor)
                gravity = Gravity.CENTER
                minWidth = dp(44)
                setPadding(dp(10), dp(4), dp(10), dp(4))
                background = roundedBg(bgColor, dp(7))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                ).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
                setOnClickListener {
                    feedback.onKeyPress(true)
                    extraKeysController.handleKeyTap(item, currentInputConnection, caretVal)
                    renderExtraKeys()
                }
                if (item.type.isModifier) {
                    setOnLongClickListener {
                        feedback.onKeyPress(true)
                        extraKeysController.handleKeyLongPress(item)
                        renderExtraKeys()
                        true
                    }
                }
            }
            row.addView(tv)
        }
    }

    private fun renderKeyboardKeys() {
        val container = keysContainer ?: return
        container.removeAllViews()
        container.layoutDirection = if (language == KeyboardLanguage.ARABIC && mode == KeyboardMode.ALPHA) {
            View.LAYOUT_DIRECTION_RTL
        } else {
            View.LAYOUT_DIRECTION_LTR
        }

        val rows = KeyboardLayouts.getRows(language, mode, shiftState)
        val rowHeightPx = dp((52f * prefs.keyboardHeightScale).toInt().coerceIn(38, 78))
        val textSizeSp = (18f * prefs.keySizeScale).coerceIn(14f, 24f)

        for (row in rows) {
            val rowView = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    rowHeightPx
                ).apply {
                    setMargins(0, dp(2), 0, dp(2))
                }
            }

            for (spec in row) {
                val displayLabel = if (spec.action == KeyAction.ENTER) {
                    resolveEnterLabel()
                } else {
                    spec.label
                }

                val isAccent = spec.action == KeyAction.ENTER ||
                    (spec.action == KeyAction.SHIFT && shiftState != ShiftState.OFF)

                val bg = when {
                    isAccent -> currentPalette.accentBackground
                    spec.isSpecial -> currentPalette.specialKeyBackground
                    else -> currentPalette.keyBackground
                }
                val fg = when {
                    isAccent -> currentPalette.accentText
                    spec.isSpecial -> currentPalette.specialKeyText
                    else -> currentPalette.keyText
                }

                val keyView = TextView(this).apply {
                    text = displayLabel
                    setTextSize(
                        TypedValue.COMPLEX_UNIT_SP,
                        if (spec.isSpecial || spec.action == KeyAction.SPACE) (textSizeSp * 0.78f) else textSizeSp
                    )
                    setTextColor(fg)
                    gravity = Gravity.CENTER
                    maxLines = 1
                    background = roundedBg(bg, dp(8))
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        spec.weight
                    ).apply {
                        setMargins(dp(2), dp(1), dp(2), dp(1))
                    }
                }

                if (spec.action == KeyAction.BACKSPACE) {
                    keyView.setOnTouchListener { v, event ->
                        when (event.action) {
                            MotionEvent.ACTION_DOWN -> {
                                v.background = roundedBg(currentPalette.keyPressed, dp(8))
                                feedback.onKeyPress(true)
                                performBackspace()
                                mainHandler.removeCallbacks(backspaceRepeatRunnable)
                                mainHandler.postDelayed(backspaceRepeatRunnable, 420L)
                                true
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                v.background = roundedBg(bg, dp(8))
                                mainHandler.removeCallbacks(backspaceRepeatRunnable)
                                true
                            }
                            else -> false
                        }
                    }
                } else {
                    keyView.setOnTouchListener { v, event ->
                        when (event.action) {
                            MotionEvent.ACTION_DOWN -> {
                                v.background = roundedBg(currentPalette.keyPressed, dp(8))
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                v.background = roundedBg(bg, dp(8))
                            }
                        }
                        false
                    }
                    keyView.setOnClickListener {
                        feedback.onKeyPress(spec.isSpecial)
                        handleKeyAction(spec)
                    }
                    if (spec.action == KeyAction.SHIFT) {
                        keyView.setOnLongClickListener {
                            feedback.onKeyPress(true)
                            shiftState = shiftState.nextOnLongPress()
                            renderKeyboardKeys()
                            true
                        }
                    } else if (spec.alternates.isNotEmpty()) {
                        keyView.setOnLongClickListener { anchor ->
                            showAlternatesPopup(anchor, spec.alternates)
                            true
                        }
                    }
                }

                rowView.addView(keyView)
            }
            container.addView(rowView)
        }
    }

    private fun renderClipboardPanel() {
        val panel = clipboardPanelContainer ?: return
        panel.removeAllViews()
        panel.setBackgroundColor(currentPalette.background)

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setBackgroundColor(currentPalette.toolbarBackground)
        }
        val title = TextView(this).apply {
            text = getString(R.string.clipboard_panel_title)
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(currentPalette.keyText)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val manageBtn = TextView(this).apply {
            text = getString(R.string.action_manage)
            textSize = 13f
            setTextColor(currentPalette.accentText)
            background = roundedBg(currentPalette.accentBackground, dp(8))
            setPadding(dp(12), dp(5), dp(12), dp(5))
            setOnClickListener {
                val intent = Intent(this@QalamInputMethodService, ClipboardManagerActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
            }
        }
        header.addView(title)
        header.addView(manageBtn)
        panel.addView(header)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        val listLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(8))
        }
        scroll.addView(listLayout)
        panel.addView(scroll)

        serviceScope.launch {
            val items = withContext(Dispatchers.IO) { app.clipboardRepository.getAllItems() }
            if (!showingClipboardPanel) return@launch
            listLayout.removeAllViews()

            if (!prefs.clipboardHistoryEnabled) {
                listLayout.addView(makePanelNotice(getString(R.string.clipboard_disabled_hint)))
                return@launch
            }

            if (items.isEmpty()) {
                listLayout.addView(makePanelNotice(getString(R.string.clipboard_empty)))
                return@launch
            }

            val pinned = items.filter { it.isPinned }
            val unpinned = items.filter { !it.isPinned }

            if (pinned.isNotEmpty()) {
                listLayout.addView(makeSectionHeader(getString(R.string.section_pinned)))
                pinned.forEach { listLayout.addView(makeClipboardRow(it)) }
            }
            if (unpinned.isNotEmpty()) {
                listLayout.addView(makeSectionHeader(getString(R.string.section_recent)))
                unpinned.forEach { listLayout.addView(makeClipboardRow(it)) }
            }
        }
    }

    private fun makePanelNotice(message: String): TextView {
        return TextView(this).apply {
            text = message
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(currentPalette.hintText)
            setPadding(dp(16), dp(24), dp(16), dp(24))
        }
    }

    private fun makeSectionHeader(title: String): TextView {
        return TextView(this).apply {
            text = title
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(currentPalette.hintText)
            setPadding(dp(6), dp(8), dp(6), dp(4))
        }
    }

    private fun makeClipboardRow(item: ClipboardItem): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBg(currentPalette.keyBackground, dp(10))
            setPadding(dp(10), dp(8), dp(8), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, dp(3), 0, dp(3))
            }
        }

        val textView = TextView(this).apply {
            text = if (item.mediaUri != null) "📎 ${item.text}" else item.text
            textSize = 14f
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setTextColor(currentPalette.keyText)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                feedback.onKeyPress(false)
                currentInputConnection?.commitText(item.text, 1)
                showingClipboardPanel = false
                refreshThemeAndRender()
            }
        }

        val pinBtn = TextView(this).apply {
            text = if (item.isPinned) "📌" else "📍"
            textSize = 14f
            setPadding(dp(8), dp(4), dp(8), dp(4))
            setOnClickListener {
                serviceScope.launch(Dispatchers.IO) {
                    app.clipboardRepository.togglePin(item.id)
                    withContext(Dispatchers.Main) { renderClipboardPanel() }
                }
            }
        }

        val deleteBtn = TextView(this).apply {
            text = "✕"
            textSize = 14f
            setTextColor(currentPalette.hintText)
            setPadding(dp(8), dp(4), dp(6), dp(4))
            setOnClickListener {
                serviceScope.launch(Dispatchers.IO) {
                    app.clipboardRepository.deleteItem(item.id)
                    withContext(Dispatchers.Main) { renderClipboardPanel() }
                }
            }
        }

        row.addView(textView)
        row.addView(pinBtn)
        row.addView(deleteBtn)
        return row
    }

    private fun handleKeyAction(spec: KeySpec) {
        val ic = currentInputConnection ?: return
        when (spec.action) {
            KeyAction.CHARACTER -> {
                undoState = null
                val out = spec.output
                if (extraKeysController.modifierState.hasActiveModifier() && out.length == 1) {
                    extraKeysController.sendModifiedChar(ic, out[0])
                    renderExtraKeys()
                    return
                }
                ic.commitText(out, 1)
                if (shiftState == ShiftState.ONCE && language == KeyboardLanguage.ENGLISH) {
                    shiftState = ShiftState.OFF
                    renderKeyboardKeys()
                }
                updateSuggestionsAsync()
            }
            KeyAction.SPACE -> {
                handleSpacePress(ic)
            }
            KeyAction.BACKSPACE -> performBackspace()
            KeyAction.ENTER -> handleEnterPress(ic)
            KeyAction.SHIFT -> {
                shiftState = shiftState.nextOnTap()
                renderKeyboardKeys()
            }
            KeyAction.SWITCH_LANG -> switchLanguage()
            KeyAction.MODE_NUMBERS -> {
                mode = KeyboardMode.NUMBERS
                renderKeyboardKeys()
            }
            KeyAction.MODE_SYMBOLS -> {
                mode = KeyboardMode.SYMBOLS
                renderKeyboardKeys()
            }
            KeyAction.MODE_ALPHA -> {
                mode = KeyboardMode.ALPHA
                renderKeyboardKeys()
            }
        }
    }

    private fun handleSpacePress(ic: InputConnection) {
        val currentWord = extractCurrentWord(ic)
        if (currentWord.isNotEmpty()) {
            serviceScope.launch {
                val correction = withContext(Dispatchers.IO) {
                    app.predictionEngine.computeAutocorrect(
                        word = currentWord,
                        activeLanguage = language.code,
                        autocorrectEnabled = prefs.autocorrectEnabled,
                        fieldAllowsAutocorrect = fieldProfile.allowsAutocorrect,
                        isTerminalOrCodeContext = fieldProfile.isCodeOrTerminal
                    )
                }
                if (correction != null && correction != currentWord) {
                    ic.beginBatchEdit()
                    ic.deleteSurroundingText(currentWord.length, 0)
                    ic.commitText("$correction ", 1)
                    ic.endBatchEdit()
                    undoState = AutocorrectUndoState(currentWord, correction)
                    recordWordSafe(correction)
                } else {
                    ic.commitText(" ", 1)
                    undoState = null
                    recordWordSafe(currentWord)
                }
                updateSuggestionsAsync()
            }
        } else {
            ic.commitText(" ", 1)
            undoState = null
            updateSuggestionsAsync()
        }
    }

    private fun performUndoAutocorrect() {
        val undo = undoState ?: return
        val ic = currentInputConnection ?: return
        val toDelete = undo.correctedWord.length + 1 // include trailing space
        ic.beginBatchEdit()
        val before = ic.getTextBeforeCursor(toDelete, 0)?.toString().orEmpty()
        if (before == "${undo.correctedWord} ") {
            ic.deleteSurroundingText(toDelete, 0)
            ic.commitText("${undo.originalWord} ", 1)
        }
        ic.endBatchEdit()
        undoState = null
        updateSuggestionsAsync()
    }

    private fun performBackspace() {
        val ic = currentInputConnection ?: return
        undoState = null
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
        updateSuggestionsAsync()
    }

    private fun handleEnterPress(ic: InputConnection) {
        val currentWord = extractCurrentWord(ic)
        if (currentWord.isNotEmpty()) {
            recordWordSafe(currentWord)
        }
        undoState = null

        val action = fieldProfile.imeAction
        if (!fieldProfile.isMultiline &&
            action != EditorInfo.IME_ACTION_NONE &&
            action != EditorInfo.IME_ACTION_UNSPECIFIED
        ) {
            ic.performEditorAction(action)
        } else {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        }
        updateSuggestionsAsync()
    }

    private fun switchLanguage() {
        language = language.toggle()
        prefs.activeLanguage = language.code
        mode = KeyboardMode.ALPHA
        shiftState = ShiftState.OFF
        undoState = null
        refreshThemeAndRender()
        updateSuggestionsAsync()
    }

    private fun applySuggestion(suggestion: Suggestion) {
        val ic = currentInputConnection ?: return
        val currentWord = extractCurrentWord(ic)
        ic.beginBatchEdit()
        if (currentWord.isNotEmpty()) {
            ic.deleteSurroundingText(currentWord.length, 0)
        }
        ic.commitText("${suggestion.text} ", 1)
        ic.endBatchEdit()
        undoState = null
        recordWordSafe(suggestion.text)
        updateSuggestionsAsync()
    }

    private fun recordWordSafe(word: String) {
        val prev = lastCommittedWord
        lastCommittedWord = word
        if (!prefs.learningEnabled || !fieldProfile.allowsLearning) return
        val lang = if (ArabicNormalizer.isArabicText(word)) "ar" else language.code
        serviceScope.launch(Dispatchers.IO) {
            app.learningRepository.recordWordUsage(
                word = word,
                language = lang,
                previousWord = prev,
                learningEnabled = prefs.learningEnabled,
                allowsLearning = fieldProfile.allowsLearning
            )
        }
    }

    private fun updateSuggestionsAsync() {
        if (!prefs.suggestionsEnabled || !fieldProfile.allowsLearning) {
            currentSuggestions = emptyList()
            renderSuggestions()
            return
        }
        val ic = currentInputConnection ?: return
        val word = extractCurrentWord(ic)
        val prev = if (word.isEmpty()) extractPreviousWord(ic) else null

        serviceScope.launch {
            val results = withContext(Dispatchers.IO) {
                if (word.isNotEmpty()) {
                    app.predictionEngine.suggestForPrefix(
                        prefix = word,
                        activeLanguage = language.code,
                        limit = 6,
                        allowFuzzy = true
                    )
                } else if (prefs.nextWordPredictionEnabled && !prev.isNullOrEmpty()) {
                    app.predictionEngine.suggestNextWords(
                        previousWord = prev,
                        activeLanguage = language.code,
                        limit = 5
                    )
                } else {
                    emptyList()
                }
            }
            currentSuggestions = results
            renderSuggestions()
        }
    }

    private fun extractCurrentWord(ic: InputConnection): String {
        val before = ic.getTextBeforeCursor(40, 0)?.toString().orEmpty()
        if (before.isEmpty()) return ""
        val sb = StringBuilder()
        for (i in before.length - 1 downTo 0) {
            val ch = before[i]
            if (ch.isLetterOrDigit() || ch == '\'' || ch == '-' || ch == '_' || ArabicNormalizer.isArabicChar(ch)) {
                sb.append(ch)
            } else {
                break
            }
        }
        return sb.reverse().toString()
    }

    private fun extractPreviousWord(ic: InputConnection): String {
        val before = ic.getTextBeforeCursor(60, 0)?.toString()?.trimEnd().orEmpty()
        if (before.isEmpty()) return ""
        val parts = before.split(Regex("[\\s.,!?;:،؛؟]+"))
        return parts.lastOrNull().orEmpty()
    }

    private fun showAlternatesPopup(anchor: View, alternates: List<String>) {
        dismissPopup()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = roundedBg(currentPalette.toolbarBackground, dp(10))
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        for (alt in alternates) {
            val tv = TextView(this).apply {
                text = alt
                textSize = 18f
                setTextColor(currentPalette.keyText)
                gravity = Gravity.CENTER
                minWidth = dp(40)
                setPadding(dp(10), dp(6), dp(10), dp(6))
                background = roundedBg(currentPalette.keyBackground, dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(dp(2), 0, dp(2), 0) }
                setOnClickListener {
                    feedback.onKeyPress(false)
                    currentInputConnection?.commitText(alt, 1)
                    dismissPopup()
                    updateSuggestionsAsync()
                }
            }
            container.addView(tv)
        }
        val popup = PopupWindow(
            container,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            elevation = 8f
            isOutsideTouchable = true
        }
        activePopup = popup
        popup.showAsDropDown(anchor, 0, -anchor.height - dp(54))
    }

    private fun dismissPopup() {
        runCatching { activePopup?.dismiss() }
        activePopup = null
    }

    private fun captureClipboardIfAllowed() {
        if (!prefs.clipboardHistoryEnabled) return
        if (!fieldProfile.allowsClipboardCapture) return
        val captured = ClipboardCaptureHelper.readPrimaryClip(this) ?: return
        if (captured.isSensitive) return

        serviceScope.launch(Dispatchers.IO) {
            app.clipboardRepository.saveItem(
                text = captured.text,
                mimeType = captured.mimeType,
                mediaUri = captured.mediaUri,
                explicitType = if (captured.mediaUri != null) captured.contentType else null,
                isSensitive = captured.isSensitive,
                maxUnpinned = prefs.clipboardMaxUnpinned,
                retentionHours = prefs.clipboardRetentionHours
            )
            if (showingClipboardPanel) {
                withContext(Dispatchers.Main) { renderClipboardPanel() }
            }
        }
    }

    private fun resolveEnterLabel(): String {
        if (fieldProfile.isMultiline) return "↵"
        return when (fieldProfile.imeAction) {
            EditorInfo.IME_ACTION_SEARCH -> "🔍"
            EditorInfo.IME_ACTION_SEND -> "➤"
            EditorInfo.IME_ACTION_NEXT -> "⇥"
            EditorInfo.IME_ACTION_GO -> "→"
            EditorInfo.IME_ACTION_DONE -> "✓"
            else -> "↵"
        }
    }

    private fun roundedBg(color: Int, radiusPx: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(color)
            cornerRadius = radiusPx.toFloat()
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }
}
