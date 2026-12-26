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
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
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
import com.qalam.keyboard.settings.PrivacySettingsActivity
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
 * Qalam Keyboard — Redesigned Android InputMethodService.
 *
 * Key design highlights:
 * - Single fixed-height Smart Top Bar (46dp) that smoothly switches between:
 *   Default Toolbar (palette, settings, clipboard, ») <-> Word Suggestions <-> Utility Keys (Esc..Tab + «)
 *   without changing keyboard height, flickering, or rebuilding keys on every keystroke.
 * - Crisp ice-blue & white Material You aesthetic (plus matching Dark & OLED themes).
 * - Complete Arabic, English, Symbols, Symbols 2, and Calculator Numpad layouts.
 * - Redesigned tabbed Clipboard panel (Recent / Pinned / All) with bottom action bar
 *   that preserves the active input session when pasting or returning to the keyboard.
 */
class QalamInputMethodService : InputMethodService() {

    private enum class ClipboardTab { RECENT, PINNED, ALL }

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
    private var activeClipboardTab: ClipboardTab = ClipboardTab.ALL

    private var fieldProfile: InputFieldProfile = InputTypeHelper.analyze(null)
    private var currentPalette: KeyboardPalette = QalamTheme.LIGHT_PALETTE
    private var currentSuggestions: List<Suggestion> = emptyList()
    private var lastCommittedWord: String? = null
    private var undoState: AutocorrectUndoState? = null
    private var activeTopBarState: TopBarState = TopBarState.TOOLBAR

    // Root views
    private var rootContainer: LinearLayout? = null
    private var smartTopBar: LinearLayout? = null
    private var topBarCenterSlot: FrameLayout? = null
    private var topBarMenuBtn: ImageView? = null
    private var topBarHideBtn: ImageView? = null

    // Three mutually exclusive content bars sharing the exact same fixed-height center slot
    private var defaultToolbarView: LinearLayout? = null
    private var suggestionsBarView: LinearLayout? = null
    private var extraKeysBarWrapper: LinearLayout? = null
    private var extraKeysItemsRow: LinearLayout? = null

    private var keysContainer: LinearLayout? = null
    private var clipboardPanelContainer: LinearLayout? = null
    private var activePopup: PopupWindow? = null

    private var clipboardManager: ClipboardManager? = null
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        captureClipboardIfAllowed()
    }

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        mainHandler.post {
            when (key) {
                PreferencesManager.KEY_EXTRA_KEYS_ENABLED,
                PreferencesManager.KEY_EXTRA_KEYS_LIST,
                PreferencesManager.KEY_CARET_VALUE -> {
                    renderExtraKeysContent()
                    updateSmartTopBar()
                }
                else -> refreshThemeAndRender()
            }
        }
    }

    private val backspaceRepeatRunnable = object : Runnable {
        override fun run() {
            performBackspace()
            mainHandler.postDelayed(this, 60L)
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
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        rootContainer = root

        // 1. Fixed-height Smart Top Bar (46dp) — anchors menu & hide buttons around shared center slot
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(46)
            )
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        smartTopBar = topBar

        // Left circular grid/menu anchor (opens Settings dashboard)
        val menuBtn = ImageView(this).apply {
            setImageResource(R.drawable.ic_kb_grid)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(7), dp(7), dp(7), dp(7))
            contentDescription = getString(R.string.cd_settings)
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply {
                marginEnd = dp(4)
            }
            setOnClickListener {
                feedback.onKeyPress(true)
                val intent = Intent(this@QalamInputMethodService, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
            }
        }
        topBarMenuBtn = menuBtn
        topBar.addView(menuBtn)

        // Shared center slot holding Toolbar, Suggestions, and Utility Keys at exact same height
        val centerSlot = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        topBarCenterSlot = centerSlot

        defaultToolbarView = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        centerSlot.addView(defaultToolbarView)

        suggestionsBarView = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        centerSlot.addView(suggestionsBarView)

        extraKeysBarWrapper = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        val extraScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        extraKeysItemsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        extraScroll.addView(extraKeysItemsRow)
        extraKeysBarWrapper?.addView(extraScroll)
        centerSlot.addView(extraKeysBarWrapper)

        topBar.addView(centerSlot)

        // Right circular hide-keyboard anchor
        val hideBtn = ImageView(this).apply {
            setImageResource(R.drawable.ic_kb_hide)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(7), dp(7), dp(7), dp(7))
            contentDescription = getString(R.string.cd_hide_keyboard)
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply {
                marginStart = dp(4)
            }
            setOnClickListener {
                feedback.onKeyPress(true)
                requestHideSelf(0)
            }
        }
        topBarHideBtn = hideBtn
        topBar.addView(hideBtn)

        root.addView(topBar)

        // 2. Main keyboard keys grid
        keysContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(4), dp(2), dp(4), dp(8))
        }
        root.addView(keysContainer)

        // 3. Redesigned Clipboard panel overlay
        clipboardPanelContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(266)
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
            mode = KeyboardMode.NUMPAD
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

    override fun onEvaluateFullscreenMode(): Boolean = false

    private fun refreshThemeAndRender() {
        currentPalette = QalamTheme.resolvePalette(this, prefs.themeMode)
        val root = rootContainer ?: return
        root.setBackgroundColor(currentPalette.background)

        smartTopBar?.setBackgroundColor(currentPalette.toolbarBackground)
        topBarMenuBtn?.apply {
            background = circleBg(currentPalette.accentBackground)
            setColorFilter(currentPalette.accentText)
        }
        topBarHideBtn?.apply {
            background = circleBg(currentPalette.keyBackground)
            setColorFilter(currentPalette.keyText)
        }

        renderDefaultToolbarContent()
        renderExtraKeysContent()
        renderSuggestionsContent()
        updateSmartTopBar()

        if (showingClipboardPanel) {
            smartTopBar?.visibility = View.GONE
            keysContainer?.visibility = View.GONE
            clipboardPanelContainer?.visibility = View.VISIBLE
            renderClipboardPanel()
        } else {
            smartTopBar?.visibility = View.VISIBLE
            clipboardPanelContainer?.visibility = View.GONE
            keysContainer?.visibility = View.VISIBLE
            renderKeyboardKeys()
        }
    }

    /**
     * Switches the shared fixed-height Smart Top Bar smoothly between
     * TOOLBAR, SUGGESTIONS, and EXTRA_KEYS with zero height jump.
     */
    private fun updateSmartTopBar() {
        val hasSuggestions = prefs.suggestionsEnabled &&
            fieldProfile.allowsLearning &&
            (currentSuggestions.isNotEmpty() || undoState != null)

        val desired = TopBarState.resolve(
            extraKeysExpanded = prefs.extraKeysRowEnabled,
            hasSuggestionsOrUndo = hasSuggestions
        )

        val changed = desired != activeTopBarState
        activeTopBarState = desired

        fun showOnly(target: View?) {
            val all = listOfNotNull(defaultToolbarView, suggestionsBarView, extraKeysBarWrapper)
            for (v in all) {
                if (v === target) {
                    if (v.visibility != View.VISIBLE) {
                        v.visibility = View.VISIBLE
                        if (changed) {
                            v.alpha = 0f
                            v.animate().alpha(1f).setDuration(110L).start()
                        } else {
                            v.alpha = 1f
                        }
                    }
                } else {
                    v.animate().cancel()
                    v.visibility = View.GONE
                }
            }
        }

        when (desired) {
            TopBarState.TOOLBAR -> showOnly(defaultToolbarView)
            TopBarState.SUGGESTIONS -> showOnly(suggestionsBarView)
            TopBarState.EXTRA_KEYS -> showOnly(extraKeysBarWrapper)
        }
    }

    /**
     * Builds the default toolbar matching الازرار.png:
     * Palette | Settings | Clipboard | » (expand utility keys)
     */
    private fun renderDefaultToolbarContent() {
        val bar = defaultToolbarView ?: return
        bar.removeAllViews()

        fun addIconAction(iconRes: Int, contentDesc: String, onClick: () -> Unit) {
            val btn = ImageView(this).apply {
                setImageResource(iconRes)
                setColorFilter(currentPalette.keyText)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setPadding(dp(8), dp(8), dp(8), dp(8))
                contentDescription = contentDesc
                background = roundedBg(android.graphics.Color.TRANSPARENT, dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                setOnTouchListener { v, ev ->
                    when (ev.action) {
                        MotionEvent.ACTION_DOWN -> v.background = roundedBg(currentPalette.keyPressed, dp(10))
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.background = roundedBg(android.graphics.Color.TRANSPARENT, dp(10))
                    }
                    false
                }
                setOnClickListener {
                    feedback.onKeyPress(true)
                    onClick()
                }
            }
            bar.addView(btn)
        }

        // Theme palette toggle
        addIconAction(R.drawable.ic_kb_palette, getString(R.string.cd_toggle_theme)) {
            val next = when (prefs.themeMode) {
                AppThemeMode.LIGHT -> AppThemeMode.DARK
                AppThemeMode.DARK -> AppThemeMode.OLED
                AppThemeMode.OLED -> AppThemeMode.LIGHT
                AppThemeMode.SYSTEM -> if (currentPalette.isDark) AppThemeMode.LIGHT else AppThemeMode.DARK
            }
            prefs.themeMode = next
            refreshThemeAndRender()
        }

        // Settings button
        addIconAction(R.drawable.ic_kb_settings, getString(R.string.cd_settings)) {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }

        // Clipboard button
        addIconAction(R.drawable.ic_kb_clipboard, getString(R.string.cd_clipboard)) {
            showingClipboardPanel = true
            refreshThemeAndRender()
        }

        // Utility keys expand button "»" RIGHT BESIDE clipboard button
        val expandBtn = TextView(this).apply {
            text = "»"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(currentPalette.keyText)
            gravity = Gravity.CENTER
            contentDescription = getString(R.string.cd_expand_extra_keys)
            background = roundedBg(android.graphics.Color.TRANSPARENT, dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            setOnTouchListener { v, ev ->
                when (ev.action) {
                    MotionEvent.ACTION_DOWN -> v.background = roundedBg(currentPalette.keyPressed, dp(10))
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.background = roundedBg(android.graphics.Color.TRANSPARENT, dp(10))
                }
                false
            }
            setOnClickListener {
                feedback.onKeyPress(true)
                prefs.extraKeysRowEnabled = true
                renderExtraKeysContent()
                updateSmartTopBar()
            }
        }
        bar.addView(expandBtn)
    }

    /**
     * Renders word suggestions matching ترشيحات.jpg:
     * Clean horizontal chips separated by thin vertical dividers inside the fixed top bar.
     */
    private fun renderSuggestionsContent() {
        val bar = suggestionsBarView ?: return
        bar.removeAllViews()
        bar.layoutDirection = if (language == KeyboardLanguage.ARABIC) {
            View.LAYOUT_DIRECTION_RTL
        } else {
            View.LAYOUT_DIRECTION_LTR
        }

        val undo = undoState
        if (undo != null) {
            val undoChip = TextView(this).apply {
                text = "↩ ${undo.originalWord}"
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                setTextColor(currentPalette.accentText)
                background = roundedBg(currentPalette.accentBackground, dp(14))
                setPadding(dp(10), dp(4), dp(10), dp(4))
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    dp(30)
                ).apply { setMargins(dp(3), 0, dp(3), 0) }
                setOnClickListener {
                    feedback.onKeyPress(true)
                    performUndoAutocorrect()
                }
            }
            bar.addView(undoChip)
        }

        val itemsToShow = currentSuggestions.take(3)
        for ((index, suggestion) in itemsToShow.withIndex()) {
            if (index > 0 || undo != null) {
                val divider = View(this).apply {
                    setBackgroundColor(currentPalette.divider)
                    layoutParams = LinearLayout.LayoutParams(dp(1), dp(18)).apply {
                        gravity = Gravity.CENTER_VERTICAL
                    }
                }
                bar.addView(divider)
            }
            val tv = TextView(this).apply {
                text = suggestion.text
                textSize = 15.5f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTypeface(null, if (index == 0) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(currentPalette.keyText)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                setPadding(dp(6), 0, dp(6), 0)
                background = roundedBg(android.graphics.Color.TRANSPARENT, dp(8))
                setOnTouchListener { v, ev ->
                    when (ev.action) {
                        MotionEvent.ACTION_DOWN -> v.background = roundedBg(currentPalette.keyPressed, dp(8))
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.background = roundedBg(android.graphics.Color.TRANSPARENT, dp(8))
                    }
                    false
                }
                setOnClickListener {
                    feedback.onKeyPress(false)
                    applySuggestion(suggestion)
                }
            }
            bar.addView(tv)
        }
    }

    /**
     * Renders the expanded utility/extra keys bar with close button "«":
     * Esc | Alt | Home | ^ | ← | → | ↓ | End | Ctrl | Tab  [«]
     */
    private fun renderExtraKeysContent() {
        val wrapper = extraKeysBarWrapper ?: return
        val row = extraKeysItemsRow ?: return
        row.removeAllViews()

        // Remove previously appended close button if any
        if (wrapper.childCount > 1) {
            wrapper.removeViews(1, wrapper.childCount - 1)
        }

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
                else -> android.graphics.Color.WHITE
            }
            val displayLabel = when {
                item.type == ExtraKeyType.CARET -> caretVal
                modMode == ModifierMode.LOCKED -> "${item.label}●"
                else -> item.label
            }

            val tv = TextView(this).apply {
                text = displayLabel
                textSize = 12.5f
                setTypeface(null, if (item.type.isModifier || modMode != ModifierMode.OFF) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(textColor)
                gravity = Gravity.CENTER
                minWidth = dp(40)
                setPadding(dp(9), dp(2), dp(9), dp(2))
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
                    renderExtraKeysContent()
                }
                if (item.type.isModifier) {
                    setOnLongClickListener {
                        feedback.onKeyPress(true)
                        extraKeysController.handleKeyLongPress(item)
                        renderExtraKeysContent()
                        true
                    }
                }
            }
            row.addView(tv)
        }

        // Collapse "«" button — closes utility keys & returns to suggestions if available, else toolbar
        val closeBtn = TextView(this).apply {
            text = "«"
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(currentPalette.specialKeyText)
            gravity = Gravity.CENTER
            contentDescription = getString(R.string.cd_collapse_extra_keys)
            background = roundedBg(currentPalette.modePillBackground, dp(8))
            layoutParams = LinearLayout.LayoutParams(dp(34), ViewGroup.LayoutParams.MATCH_PARENT).apply {
                setMargins(dp(4), dp(3), dp(2), dp(3))
            }
            setOnClickListener {
                feedback.onKeyPress(true)
                prefs.extraKeysRowEnabled = false
                updateSmartTopBar()
            }
        }
        wrapper.addView(closeBtn)
    }

    private fun renderKeyboardKeys() {
        val container = keysContainer ?: return
        container.removeAllViews()

        val rows = KeyboardLayouts.getRows(language, mode, shiftState)
        val rowHeightPx = dp((52f * prefs.keyboardHeightScale).toInt().coerceIn(38, 76))
        val textSizeSp = when (mode) {
            KeyboardMode.NUMPAD -> (22f * prefs.keySizeScale).coerceIn(18f, 28f)
            else -> (19f * prefs.keySizeScale).coerceIn(15f, 25f)
        }

        for (row in rows) {
            val rowView = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_LTR
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    rowHeightPx
                ).apply {
                    setMargins(0, dp(2), 0, dp(2))
                }
            }
            for (spec in row) {
                rowView.addView(buildKeyView(spec, rowHeightPx, textSizeSp))
            }
            container.addView(rowView)
        }
    }

    private fun buildKeyView(spec: KeySpec, rowHeightPx: Int, baseTextSizeSp: Float): View {
        val isAccent = spec.isAccent || (spec.action == KeyAction.SHIFT && shiftState != ShiftState.OFF)
        val bgColor = when {
            isAccent -> currentPalette.accentBackground
            spec.isPill && spec.isSpecial -> currentPalette.modePillBackground
            spec.isSpecial -> currentPalette.specialKeyBackground
            else -> currentPalette.keyBackground
        }
        val fgColor = when {
            isAccent -> currentPalette.accentText
            spec.isSpecial -> currentPalette.specialKeyText
            else -> currentPalette.keyText
        }
        val cornerRadiusPx = if (spec.isPill) rowHeightPx / 2 else dp(8)

        val frame = FrameLayout(this).apply {
            background = roundedBg(bgColor, cornerRadiusPx)
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.MATCH_PARENT,
                spec.weight
            ).apply {
                setMargins(dp(2), dp(1), dp(2), dp(1))
            }
        }

        // Primary label OR crisp vector icon
        when (spec.action) {
            KeyAction.BACKSPACE -> {
                val icon = ImageView(this).apply {
                    setImageResource(R.drawable.ic_kb_backspace)
                    setColorFilter(fgColor)
                    scaleType = ImageView.ScaleType.CENTER_INSIDE
                    layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
                }
                frame.addView(icon)
            }
            KeyAction.SWITCH_LANG -> {
                val icon = ImageView(this).apply {
                    setImageResource(R.drawable.ic_kb_globe)
                    setColorFilter(fgColor)
                    scaleType = ImageView.ScaleType.CENTER_INSIDE
                    layoutParams = FrameLayout.LayoutParams(dp(21), dp(21), Gravity.CENTER)
                }
                frame.addView(icon)
            }
            KeyAction.ENTER -> {
                val iconRes = if (!fieldProfile.isMultiline && fieldProfile.imeAction == EditorInfo.IME_ACTION_SEARCH) {
                    R.drawable.ic_kb_search
                } else {
                    R.drawable.ic_kb_enter
                }
                val icon = ImageView(this).apply {
                    setImageResource(iconRes)
                    setColorFilter(fgColor)
                    scaleType = ImageView.ScaleType.CENTER_INSIDE
                    layoutParams = FrameLayout.LayoutParams(dp(23), dp(23), Gravity.CENTER)
                }
                frame.addView(icon)
            }
            else -> {
                val labelTv = TextView(this).apply {
                    text = spec.label
                    setTextColor(fgColor)
                    gravity = Gravity.CENTER
                    maxLines = if (spec.label.contains("\n")) 2 else 1
                    val sp = when {
                        spec.action == KeyAction.SPACE -> 14.5f
                        spec.label.contains("\n") -> 11f
                        spec.isPill -> 14.5f
                        spec.isSpecial -> (baseTextSizeSp * 0.85f).coerceIn(13f, 20f)
                        else -> baseTextSizeSp
                    }
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
                    if (spec.isPill || spec.label.contains("\n")) {
                        setTypeface(null, Typeface.BOLD)
                    }
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        Gravity.CENTER
                    )
                }
                frame.addView(labelTv)

                // Subtle superscript corner hint (Arabic-Indic digits on top row, etc.)
                val hintText = spec.hint
                if (!hintText.isNullOrEmpty()) {
                    val hintTv = TextView(this).apply {
                        text = hintText
                        setTextColor(currentPalette.hintText)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            Gravity.TOP or Gravity.END
                        ).apply {
                            setMargins(0, dp(2), dp(4), 0)
                        }
                    }
                    frame.addView(hintTv)
                }
            }
        }

        // Touch & click behavior
        if (spec.action == KeyAction.BACKSPACE) {
            frame.setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        v.background = roundedBg(currentPalette.keyPressed, cornerRadiusPx)
                        feedback.onKeyPress(true)
                        performBackspace()
                        mainHandler.removeCallbacks(backspaceRepeatRunnable)
                        mainHandler.postDelayed(backspaceRepeatRunnable, 400L)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.background = roundedBg(bgColor, cornerRadiusPx)
                        mainHandler.removeCallbacks(backspaceRepeatRunnable)
                        true
                    }
                    else -> false
                }
            }
        } else {
            frame.setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> v.background = roundedBg(currentPalette.keyPressed, cornerRadiusPx)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.background = roundedBg(bgColor, cornerRadiusPx)
                }
                false
            }
            frame.setOnClickListener {
                feedback.onKeyPress(spec.isSpecial)
                handleKeyAction(spec)
            }
            if (spec.action == KeyAction.SHIFT) {
                frame.setOnLongClickListener {
                    feedback.onKeyPress(true)
                    shiftState = shiftState.nextOnLongPress()
                    renderKeyboardKeys()
                    true
                }
            } else if (spec.alternates.isNotEmpty()) {
                frame.setOnLongClickListener { anchor ->
                    showAlternatesPopup(anchor, spec.alternates)
                    true
                }
            }
        }
        return frame
    }

    /**
     * Redesigned Clipboard Panel matching الحافضه.jpg:
     * - Top tabs: الحافظة (Recent) | المثبتة (Pinned) | الكل (All) with underline indicator
     * - Clean divider-separated list rows with ⋮ actions + pin icon + tap-to-paste
     * - Bottom teal-blue bar: Trash | Settings | Lock | + | [Keyboard]
     */
    private fun renderClipboardPanel() {
        val panel = clipboardPanelContainer ?: return
        panel.removeAllViews()
        panel.setBackgroundColor(currentPalette.clipboardBg)

        // Top tab bar
        val tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(currentPalette.clipboardTabBarBg)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(42)
            )
        }
        val tabs = listOf(
            ClipboardTab.ALL to R.string.tab_all,
            ClipboardTab.PINNED to R.string.tab_pinned,
            ClipboardTab.RECENT to R.string.tab_clipboard
        )
        for ((tab, labelRes) in tabs) {
            val isActive = tab == activeClipboardTab
            val tabWrapper = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener {
                    feedback.onKeyPress(true)
                    activeClipboardTab = tab
                    renderClipboardPanel()
                }
            }
            val labelTv = TextView(this).apply {
                text = getString(labelRes)
                textSize = 14f
                setTypeface(null, if (isActive) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (isActive) currentPalette.clipboardTabActive else currentPalette.hintText)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            }
            val indicator = View(this).apply {
                setBackgroundColor(if (isActive) currentPalette.clipboardTabActive else android.graphics.Color.TRANSPARENT)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3))
            }
            tabWrapper.addView(labelTv)
            tabWrapper.addView(indicator)
            tabBar.addView(tabWrapper)
        }
        panel.addView(tabBar)

        // Scrollable items list
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        val listLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(listLayout)
        panel.addView(scroll)

        // Bottom teal-blue action bar matching الحافضه.jpg
        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(currentPalette.clipboardBottomBarBg)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(46)
            )
            setPadding(dp(8), 0, dp(8), 0)
        }

        fun addBottomIcon(iconRes: Int, contentDesc: String, onClick: () -> Unit) {
            val iv = ImageView(this).apply {
                setImageResource(iconRes)
                setColorFilter(android.graphics.Color.WHITE)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setPadding(dp(11), dp(11), dp(11), dp(11))
                contentDescription = contentDesc
                layoutParams = LinearLayout.LayoutParams(dp(46), ViewGroup.LayoutParams.MATCH_PARENT)
                setOnClickListener {
                    feedback.onKeyPress(true)
                    onClick()
                }
            }
            bottomBar.addView(iv)
        }

        // Trash: clear unpinned items safely
        addBottomIcon(R.drawable.ic_kb_trash, getString(R.string.action_clear_unpinned)) {
            serviceScope.launch(Dispatchers.IO) {
                app.clipboardRepository.clearUnpinned()
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@QalamInputMethodService, R.string.toast_unpinned_cleared, Toast.LENGTH_SHORT).show()
                    renderClipboardPanel()
                }
            }
        }
        // Settings: open full Clipboard Manager
        addBottomIcon(R.drawable.ic_kb_settings, getString(R.string.title_clipboard_manager)) {
            val intent = Intent(this, ClipboardManagerActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }
        // Lock: open Privacy Settings
        addBottomIcon(R.drawable.ic_kb_lock, getString(R.string.title_privacy_settings)) {
            val intent = Intent(this, PrivacySettingsActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }
        // Add: open full Clipboard Manager to add/edit entries
        addBottomIcon(R.drawable.ic_kb_add, getString(R.string.action_add)) {
            val intent = Intent(this, ClipboardManagerActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }

        // Spacer
        bottomBar.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        })

        // Keyboard button: return directly to active keyboard preserving input session
        addBottomIcon(R.drawable.ic_kb_keyboard, getString(R.string.action_return_keyboard)) {
            showingClipboardPanel = false
            refreshThemeAndRender()
        }

        panel.addView(bottomBar)

        // Load items asynchronously
        serviceScope.launch {
            val allItems = withContext(Dispatchers.IO) { app.clipboardRepository.getAllItems() }
            if (!showingClipboardPanel) return@launch
            listLayout.removeAllViews()

            if (!prefs.clipboardHistoryEnabled) {
                listLayout.addView(makePanelNotice(getString(R.string.clipboard_disabled_hint)))
                return@launch
            }

            val filtered = when (activeClipboardTab) {
                ClipboardTab.PINNED -> allItems.filter { it.isPinned }
                ClipboardTab.RECENT -> allItems.filter { !it.isPinned }
                ClipboardTab.ALL -> allItems
            }

            if (filtered.isEmpty()) {
                listLayout.addView(makePanelNotice(getString(R.string.clipboard_empty)))
                return@launch
            }

            filtered.forEachIndexed { idx, item ->
                listLayout.addView(makeClipboardRow(item))
                if (idx < filtered.size - 1) {
                    listLayout.addView(View(this@QalamInputMethodService).apply {
                        setBackgroundColor(currentPalette.clipboardRowDivider)
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            dp(1)
                        )
                    })
                }
            }
        }
    }

    private fun makePanelNotice(message: String): TextView {
        return TextView(this).apply {
            text = message
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(currentPalette.hintText)
            setPadding(dp(16), dp(28), dp(16), dp(28))
        }
    }

    private fun makeClipboardRow(item: ClipboardItem): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setPadding(dp(6), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // More options (⋮)
        val moreBtn = ImageView(this).apply {
            setImageResource(R.drawable.ic_kb_more)
            setColorFilter(currentPalette.hintText)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(6), dp(6), dp(6), dp(6))
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setOnClickListener { anchor ->
                feedback.onKeyPress(true)
                showClipItemMenu(anchor, item)
            }
        }

        // Pin / Unpin icon
        val pinBtn = ImageView(this).apply {
            setImageResource(if (item.isPinned) R.drawable.ic_kb_pin else R.drawable.ic_kb_pin_outline)
            setColorFilter(if (item.isPinned) currentPalette.clipboardTabActive else currentPalette.hintText)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(6), dp(6), dp(6), dp(6))
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setOnClickListener {
                feedback.onKeyPress(true)
                serviceScope.launch(Dispatchers.IO) {
                    app.clipboardRepository.togglePin(item.id)
                    withContext(Dispatchers.Main) { renderClipboardPanel() }
                }
            }
        }

        // Content text — single tap pastes immediately & preserves active input session
        val textView = TextView(this).apply {
            text = if (item.mediaUri != null) "📎 ${item.text}" else item.text
            textSize = 15f
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setTextColor(currentPalette.keyText)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(dp(8), 0, dp(4), 0)
            }
            setOnClickListener {
                feedback.onKeyPress(false)
                currentInputConnection?.commitText(item.text, 1)
                showingClipboardPanel = false
                refreshThemeAndRender()
            }
        }

        row.addView(moreBtn)
        row.addView(pinBtn)
        row.addView(textView)
        return row
    }

    private fun showClipItemMenu(anchor: View, item: ClipboardItem) {
        dismissPopup()
        val menu = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = roundedBg(currentPalette.keyBackground, dp(10))
            setPadding(dp(6), dp(4), dp(6), dp(4))
        }

        fun addAction(label: String, onClick: () -> Unit) {
            menu.addView(TextView(this).apply {
                text = label
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                setTextColor(currentPalette.keyText)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                setOnClickListener {
                    dismissPopup()
                    onClick()
                }
            })
        }

        addAction(getString(R.string.action_copy)) {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("qalam", item.text))
            Toast.makeText(this, R.string.toast_copied, Toast.LENGTH_SHORT).show()
        }
        addAction(getString(R.string.action_delete)) {
            serviceScope.launch(Dispatchers.IO) {
                app.clipboardRepository.deleteItem(item.id)
                withContext(Dispatchers.Main) { renderClipboardPanel() }
            }
        }

        val popup = PopupWindow(
            menu,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            elevation = 8f
            isOutsideTouchable = true
        }
        activePopup = popup
        popup.showAsDropDown(anchor, 0, -dp(4))
    }

    private fun handleKeyAction(spec: KeySpec) {
        val ic = currentInputConnection ?: return
        when (spec.action) {
            KeyAction.CHARACTER -> {
                undoState = null
                val out = spec.output
                if (extraKeysController.modifierState.hasActiveModifier() && out.length == 1) {
                    extraKeysController.sendModifiedChar(ic, out[0])
                    renderExtraKeysContent()
                    return
                }
                ic.commitText(out, 1)
                if (shiftState == ShiftState.ONCE && language == KeyboardLanguage.ENGLISH) {
                    shiftState = ShiftState.OFF
                    renderKeyboardKeys()
                }
                updateSuggestionsAsync()
            }
            KeyAction.SPACE -> handleSpacePress(ic)
            KeyAction.BACKSPACE -> performBackspace()
            KeyAction.ENTER -> handleEnterPress(ic)
            KeyAction.SHIFT -> {
                shiftState = shiftState.nextOnTap()
                renderKeyboardKeys()
            }
            KeyAction.SWITCH_LANG -> switchLanguage()
            KeyAction.MODE_NUMBERS, KeyAction.MODE_SYMBOLS -> {
                mode = KeyboardMode.SYMBOLS
                renderKeyboardKeys()
            }
            KeyAction.MODE_SYMBOLS2 -> {
                mode = KeyboardMode.SYMBOLS2
                renderKeyboardKeys()
            }
            KeyAction.MODE_NUMPAD -> {
                mode = KeyboardMode.NUMPAD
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
        val toDelete = undo.correctedWord.length + 1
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
        renderKeyboardKeys()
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

    /**
     * Updates ONLY the Smart Top Bar (suggestions <-> default toolbar).
     * Never rebuilds the keyboard key grid on keystrokes.
     */
    private fun updateSuggestionsAsync() {
        if (!prefs.suggestionsEnabled || !fieldProfile.allowsLearning) {
            currentSuggestions = emptyList()
            renderSuggestionsContent()
            updateSmartTopBar()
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
                        limit = 4,
                        allowFuzzy = true
                    )
                } else if (prefs.nextWordPredictionEnabled && !prev.isNullOrEmpty()) {
                    app.predictionEngine.suggestNextWords(
                        previousWord = prev,
                        activeLanguage = language.code,
                        limit = 3
                    )
                } else {
                    emptyList()
                }
            }
            currentSuggestions = results
            renderSuggestionsContent()
            updateSmartTopBar()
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
            background = roundedBg(currentPalette.extraBarBackground, dp(10))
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

    private fun roundedBg(color: Int, radiusPx: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(color)
            cornerRadius = radiusPx.toFloat()
        }
    }

    private fun circleBg(color: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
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
