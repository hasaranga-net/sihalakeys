package com.sihalakeys.ime

import android.app.AlertDialog
import android.content.Intent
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
 * Android InputMethodService hosting the Rust-backed SihalaKeys engine.
 *
 * Delegates all Sinhala phonetic (Singlish) transliteration, Wijesekera Kombuwa
 * reordering, layout definitions, emoji data, and word predictions to Rust via JNI.
 */
class SihalaImeService : InputMethodService(), KeyboardView.Listener {

    private lateinit var engine: RustEngine
    private lateinit var rootView: LinearLayout
    private lateinit var topBar: LinearLayout
    private lateinit var modeChip: TextView
    private lateinit var rawInputBadge: TextView
    private lateinit var suggestionsRow: LinearLayout
    private lateinit var btnTheme: TextView
    private lateinit var btnSettings: TextView
    private lateinit var keyboardView: KeyboardView

    private lateinit var emojiPanel: LinearLayout
    private lateinit var emojiTabs: LinearLayout
    private lateinit var emojiGrid: GridLayout
    private lateinit var btnEmojiBack: TextView
    private lateinit var btnEmojiBackspace: TextView

    private var emojiCategories: List<EmojiCategory> = emptyList()
    private var currentTheme: ThemePalette = Themes.SIHALA_BLUE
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
        modeChip = view.findViewById(R.id.modeChip)
        rawInputBadge = view.findViewById(R.id.rawInputBadge)
        suggestionsRow = view.findViewById(R.id.suggestionsRow)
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
            val out = engine.cycleMode()
            applyOutput(out)
        }
        modeChip.setOnLongClickListener {
            showModePickerDialog()
            true
        }
        btnTheme.setOnClickListener {
            val next = Themes.next(currentTheme.id)
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit()
                .putString(KEY_THEME, next.id)
                .apply()
            applyTheme(next)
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

        setupEmojiTabs()
        loadPreferences()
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
            // Use KEYCODE_DEL so Android editors also handle selections, emojis, and combining marks cleanly.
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

    private fun renderSuggestions(items: List<String>) {
        suggestionsRow.removeAllViews()
        val dp = resources.displayMetrics.density
        for ((idx, word) in items.withIndex()) {
            val tv = TextView(this).apply {
                text = word
                textSize = 14f
                gravity = Gravity.CENTER
                setPadding((12 * dp).toInt(), (4 * dp).toInt(), (12 * dp).toInt(), (4 * dp).toInt())
                setTextColor(if (idx == 0) currentTheme.background else currentTheme.chipText)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 14 * dp
                    setColor(if (idx == 0) currentTheme.accent else currentTheme.chipBackground)
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    (30 * dp).toInt()
                ).apply {
                    marginEnd = (6 * dp).toInt()
                }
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
            val tab = TextView(this).apply {
                text = "${category.icon} ${category.name}"
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding((10 * dp).toInt(), 0, (10 * dp).toInt(), 0)
                setTextColor(currentTheme.keyText)
                setOnClickListener { renderEmojiCategory(index) }
            }
            emojiTabs.addView(tab)
        }
        renderEmojiCategory(0)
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
        val theme = Themes.byId(prefs.getString(KEY_THEME, Themes.SIHALA_BLUE.id))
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
        topBar.setBackgroundColor(palette.topBarBackground)
        emojiPanel.setBackgroundColor(palette.background)
        keyboardView.setTheme(palette)

        modeChip.setTextColor(palette.background)
        modeChip.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 15 * dp
            setColor(palette.accent)
        }
        rawInputBadge.setTextColor(palette.keyHintText)
        btnTheme.setTextColor(palette.keyText)
        btnSettings.setTextColor(palette.keyText)
        btnEmojiBack.setTextColor(palette.keyText)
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
