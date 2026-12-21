package com.sihalakeys.ime

import android.app.AlertDialog
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Android InputMethodService with a FlorisBoard-inspired Material 3 Smartbar &
 * Canvas keyboard UI backed by the Rust SihalaKeys engine via JNI.
 */
class SihalaImeService : InputMethodService(), KeyboardView.Listener {

    private lateinit var engine: RustEngine
    private lateinit var rootView: LinearLayout
    private lateinit var topBar: LinearLayout
    private lateinit var smartbarDivider: View
    private lateinit var emojiDivider: View
    private lateinit var modeChip: TextView
    private lateinit var rawInputBadge: TextView
    private lateinit var suggestionsRow: LinearLayout
    private lateinit var btnClipboard: TextView
    private lateinit var btnTheme: TextView
    private lateinit var btnSettings: TextView
    private lateinit var keyboardView: KeyboardView

    private lateinit var emojiPanel: LinearLayout
    private lateinit var emojiTabs: LinearLayout
    private lateinit var emojiGrid: GridLayout
    private lateinit var btnEmojiBack: TextView
    private lateinit var btnEmojiBackspace: TextView

    private var emojiCategories: List<EmojiCategory> = emptyList()
    private var currentEmojiTab: Int = 0
    private var currentTheme: ThemePalette = Themes.FLORIS_DARK
    private var imeActionId: Int = EditorInfo.IME_ACTION_NONE
    private var isComposing: Boolean = false
    private var hasTextSelection: Boolean = false

    override fun onCreate() {
        super.onCreate()
        engine = RustEngine()
        emojiCategories = engine.getEmojis()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::engine.isInitialized) {
            engine.close()
        }
    }

    override fun onCreateInputView(): View {
        val view = layoutInflater.inflate(R.layout.ime_container, null)
        rootView = view.findViewById(R.id.imeRoot)
        topBar = view.findViewById(R.id.topBar)
        smartbarDivider = view.findViewById(R.id.smartbarDivider)
        emojiDivider = view.findViewById(R.id.emojiDivider)
        modeChip = view.findViewById(R.id.modeChip)
        rawInputBadge = view.findViewById(R.id.rawInputBadge)
        suggestionsRow = view.findViewById(R.id.suggestionsRow)
        btnClipboard = view.findViewById(R.id.btnClipboard)
        btnTheme = view.findViewById(R.id.btnTheme)
        btnSettings = view.findViewById(R.id.btnSettings)
        keyboardView = view.findViewById(R.id.keyboardView)

        emojiPanel = view.findViewById(R.id.emojiPanel)
        emojiTabs = view.findViewById(R.id.emojiTabs)
        emojiGrid = view.findViewById(R.id.emojiGrid)
        btnEmojiBack = view.findViewById(R.id.btnEmojiBack)
        btnEmojiBackspace = view.findViewById(R.id.btnEmojiBackspace)

        keyboardView.listener = this

        modeChip.setOnClickListener {
            applyOutput(engine.cycleMode())
        }
        modeChip.setOnLongClickListener {
            showModePickerDialog()
            true
        }
        btnClipboard.setOnClickListener {
            pasteFromClipboard()
        }
        btnTheme.setOnClickListener {
            val next = Themes.next(currentTheme.id)
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit()
                .putString(KEY_THEME, next.id)
                .apply()
            applyTheme(next)
            setupEmojiTabs()
            renderSuggestions(engine.getState().suggestions)
        }
        btnSettings.setOnClickListener {
            val intent = Intent(this, SettingsActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }

        btnEmojiBack.setOnClickListener { showEmojiPanel(false) }
        btnEmojiBackspace.setOnClickListener { handleBackspace() }

        loadPreferences()
        setupEmojiTabs()
        keyboardView.setLayout(engine.getLayout())
        renderState(engine.getState())
        return view
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        imeActionId = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        val enterLabel = when (imeActionId) {
            EditorInfo.IME_ACTION_SEARCH -> "🔍"
            EditorInfo.IME_ACTION_SEND -> "➤"
            EditorInfo.IME_ACTION_GO -> "Go"
            EditorInfo.IME_ACTION_NEXT -> "Next"
            EditorInfo.IME_ACTION_DONE -> "Done"
            else -> "↵"
        }
        if (::keyboardView.isInitialized) {
            if (!restarting && ::engine.isInitialized) {
                engine.clearBuffers()
                isComposing = false
                hasTextSelection = false
            }
            loadPreferences()
            setupEmojiTabs()
            keyboardView.setEnterLabel(enterLabel)
            showEmojiPanel(false)
            keyboardView.setLayout(engine.getLayout())
            renderState(engine.getState())
        }
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        hasTextSelection = newSelStart != newSelEnd
        if (!::engine.isInitialized) return

        val selectionMovedOutsideComposing =
            hasTextSelection ||
                (candidatesEnd >= 0 && (newSelStart != candidatesEnd || newSelEnd != candidatesEnd))

        if (selectionMovedOutsideComposing) {
            val out = engine.clearBuffers()
            if (isComposing) {
                currentInputConnection?.finishComposingText()
                isComposing = false
            }
            if (::modeChip.isInitialized) {
                renderState(out)
            }
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        if (::engine.isInitialized) {
            val flushed = engine.commitComposing()
            if (flushed.commitText.isNotEmpty()) {
                currentInputConnection?.commitText(flushed.commitText, 1)
            }
            currentInputConnection?.finishComposingText()
            isComposing = false
        }
    }

    override fun onKeyPress(key: KeyDef) {
        when (key.kind) {
            "char" -> applyOutput(engine.processKey(key.output))
            "shift" -> applyOutput(engine.toggleShift())
            "backspace" -> handleBackspace()
            "space" -> applyOutput(engine.space())
            "enter" -> applyOutput(engine.enter())
            "lang" -> applyOutput(engine.cycleMode())
            "symbols" -> applyOutput(engine.setLayer("symbols"))
            "symbols2" -> applyOutput(engine.setLayer("symbols2"))
            "alpha" -> applyOutput(engine.setLayer("alpha"))
            "emoji" -> showEmojiPanel(emojiPanel.visibility != View.VISIBLE)
        }
    }

    override fun onLangLongPress() {
        showModePickerDialog()
    }

    override fun onCursorMove(deltaChars: Int) {
        val ic = currentInputConnection ?: return
        if (isComposing) {
            val flushed = engine.commitComposing()
            if (flushed.commitText.isNotEmpty()) {
                ic.commitText(flushed.commitText, 1)
            }
            ic.finishComposingText()
            isComposing = false
            renderState(flushed)
        } else {
            engine.clearBuffers()
        }
        val keyCode = if (deltaChars > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        val count = kotlin.math.abs(deltaChars)
        repeat(count) {
            sendDownUpKeyEvents(keyCode)
        }
    }

    private fun pasteFromClipboard() {
        val ic = currentInputConnection ?: return
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip
        val text = if (clip != null && clip.itemCount > 0) {
            clip.getItemAt(0).coerceToText(this)?.toString()
        } else {
            null
        }
        if (text.isNullOrEmpty()) return

        val out = engine.clearBuffers()
        if (isComposing) {
            ic.finishComposingText()
            isComposing = false
        }
        ic.commitText(text, 1)
        hasTextSelection = false
        renderState(out)
    }

    private fun handleBackspace() {
        val ic = currentInputConnection
        val selected = ic?.getSelectedText(0)
        if (ic != null && (!selected.isNullOrEmpty() || hasTextSelection)) {
            val out = engine.clearBuffers()
            ic.finishComposingText()
            isComposing = false
            ic.commitText("", 1)
            hasTextSelection = false
            renderState(out)
            return
        }

        val out = engine.backspace()
        if (out.deleteBeforeCursor == 1 && out.commitText.isEmpty() && out.composingText.isEmpty()) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            if (isComposing) {
                ic?.setComposingText("", 1)
                ic?.finishComposingText()
                isComposing = false
            }
            if (out.layoutChanged) {
                keyboardView.setLayout(engine.getLayout())
            }
            renderState(out)
            return
        }
        applyOutput(out)
    }

    private fun applyOutput(out: EngineOutput) {
        val ic = currentInputConnection
        if (ic != null) {
            if (out.deleteBeforeCursor > 0) {
                ic.deleteSurroundingText(out.deleteBeforeCursor, 0)
            }
            if (out.commitText.isNotEmpty()) {
                ic.commitText(out.commitText, 1)
                isComposing = false
            }
            if (out.composingText.isNotEmpty()) {
                ic.setComposingText(out.composingText, 1)
                isComposing = true
            } else if (isComposing) {
                ic.setComposingText("", 1)
                ic.finishComposingText()
                isComposing = false
            }
            if (out.performEnterAction) {
                when (imeActionId) {
                    EditorInfo.IME_ACTION_SEARCH,
                    EditorInfo.IME_ACTION_SEND,
                    EditorInfo.IME_ACTION_GO,
                    EditorInfo.IME_ACTION_NEXT,
                    EditorInfo.IME_ACTION_DONE -> ic.performEditorAction(imeActionId)
                    else -> {
                        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
                        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
                    }
                }
            }
        }
        if (out.layoutChanged) {
            keyboardView.setLayout(engine.getLayout())
        }
        renderState(out)
    }

    private fun renderState(out: EngineOutput) {
        modeChip.text = when (out.mode) {
            "phonetic" -> "සිං"
            "wijesekera" -> "විජේ"
            else -> "EN"
        }
        if (out.rawInput.isNotEmpty() && out.mode == "phonetic") {
            rawInputBadge.visibility = View.VISIBLE
            rawInputBadge.text = "${out.rawInput} →"
        } else {
            rawInputBadge.visibility = View.GONE
        }
        renderSuggestions(out.suggestions)
    }

    /**
     * FlorisBoard-style Smartbar inline candidates separated by subtle hairline dividers.
     */
    private fun renderSuggestions(items: List<String>) {
        suggestionsRow.removeAllViews()
        val dp = resources.displayMetrics.density
        for ((idx, word) in items.withIndex()) {
            if (idx > 0) {
                val sep = View(this).apply {
                    setBackgroundColor(currentTheme.smartbarDivider)
                    layoutParams = LinearLayout.LayoutParams(
                        (1 * dp).toInt().coerceAtLeast(1),
                        (18 * dp).toInt()
                    )
                }
                suggestionsRow.addView(sep)
            }

            val tv = TextView(this).apply {
                text = word
                textSize = if (idx == 0) 15f else 14f
                typeface = if (idx == 0) {
                    Typeface.create("sans-serif-medium", Typeface.NORMAL)
                } else {
                    Typeface.create("sans-serif", Typeface.NORMAL)
                }
                gravity = Gravity.CENTER
                setPadding((14 * dp).toInt(), (4 * dp).toInt(), (14 * dp).toInt(), (4 * dp).toInt())
                setTextColor(if (idx == 0) currentTheme.chipPrimaryText else currentTheme.chipText)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setOnClickListener {
                    applyOutput(engine.selectSuggestion(word))
                }
            }
            suggestionsRow.addView(tv)
        }
    }

    private fun showEmojiPanel(show: Boolean) {
        keyboardView.visibility = if (show) View.GONE else View.VISIBLE
        emojiPanel.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun setupEmojiTabs() {
        emojiTabs.removeAllViews()
        if (emojiCategories.isEmpty()) return
        val dp = resources.displayMetrics.density
        emojiCategories.forEachIndexed { index, category ->
            val isSelected = index == currentEmojiTab
            val wrapper = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setOnClickListener {
                    currentEmojiTab = index
                    setupEmojiTabs()
                    renderEmojiCategory(index)
                }
            }
            val label = TextView(this).apply {
                text = "${category.icon} ${category.name}"
                textSize = 12f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER
                setPadding((12 * dp).toInt(), 0, (12 * dp).toInt(), 0)
                setTextColor(if (isSelected) currentTheme.accent else currentTheme.keyHintText)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    0,
                    1f
                )
            }
            val indicator = View(this).apply {
                setBackgroundColor(if (isSelected) currentTheme.accent else 0x00000000)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    (2.5f * dp).toInt()
                )
            }
            wrapper.addView(label)
            wrapper.addView(indicator)
            emojiTabs.addView(wrapper)
        }
        renderEmojiCategory(currentEmojiTab)
    }

    private fun renderEmojiCategory(index: Int) {
        val cat = emojiCategories.getOrNull(index) ?: return
        emojiGrid.removeAllViews()
        val cellSize = (resources.displayMetrics.widthPixels - (12 * resources.displayMetrics.density).toInt()) / 8
        for (emoji in cat.emojis) {
            val tv = TextView(this).apply {
                text = emoji
                textSize = 22f
                gravity = Gravity.CENTER
                layoutParams = GridLayout.LayoutParams().apply {
                    width = cellSize
                    height = (40 * resources.displayMetrics.density).toInt()
                }
                setOnClickListener {
                    applyOutput(engine.insertEmoji(emoji))
                }
            }
            emojiGrid.addView(tv)
        }
    }

    private fun showModePickerDialog() {
        val labels = arrayOf("සිංහල (Singlish Phonetic)", "සිංහල (විජේසේකර)", "English (QWERTY)")
        val modes = arrayOf("phonetic", "wijesekera", "english")
        val dialog = AlertDialog.Builder(this)
            .setTitle("Select Keyboard Mode")
            .setItems(labels) { _, which ->
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                    .edit()
                    .putString(KEY_MODE, modes[which])
                    .apply()
                applyOutput(engine.setMode(modes[which]))
            }
            .create()
        val lp = dialog.window?.attributes
        lp?.token = keyboardView.windowToken
        lp?.type = WindowManager.LayoutParams.TYPE_APPLICATION_ATTACHED_DIALOG
        dialog.window?.attributes = lp
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
        dialog.show()
    }

    private fun loadPreferences() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val theme = Themes.byId(prefs.getString(KEY_THEME, Themes.FLORIS_DARK.id))
        applyTheme(theme)
        keyboardView.vibrationEnabled = prefs.getBoolean(KEY_VIBRATION, true)
        keyboardView.showHints = prefs.getBoolean(KEY_HINTS, true)
        val defaultMode = prefs.getString(KEY_MODE, "phonetic") ?: "phonetic"
        if (engine.getState().mode != defaultMode && engine.getState().rawInput.isEmpty()) {
            engine.setMode(defaultMode)
        }
    }

    private fun applyTheme(palette: ThemePalette) {
        currentTheme = palette
        val dp = resources.displayMetrics.density
        rootView.setBackgroundColor(palette.background)
        topBar.setBackgroundColor(palette.smartbarBackground)
        smartbarDivider.setBackgroundColor(palette.smartbarDivider)
        emojiDivider.setBackgroundColor(palette.smartbarDivider)
        emojiPanel.setBackgroundColor(palette.background)
        keyboardView.setTheme(palette)

        // Soft tonal pill for mode chip (FlorisBoard style)
        modeChip.setTextColor(palette.accent)
        modeChip.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 14 * dp
            setColor(palette.accentSoft)
        }
        rawInputBadge.setTextColor(palette.keyHintText)
        btnClipboard.setTextColor(palette.keyHintText)
        btnTheme.setTextColor(palette.keyHintText)
        btnSettings.setTextColor(palette.keyHintText)

        btnEmojiBack.setTextColor(palette.keyText)
        btnEmojiBack.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 15 * dp
            setColor(palette.keySpecialBackground)
        }
        btnEmojiBackspace.setTextColor(palette.keyText)
    }

    companion object {
        const val PREFS_NAME = "sihalakeys_prefs"
        const val KEY_THEME = "theme_id"
        const val KEY_MODE = "default_mode"
        const val KEY_VIBRATION = "vibration_enabled"
        const val KEY_HINTS = "show_hints"
    }
}
