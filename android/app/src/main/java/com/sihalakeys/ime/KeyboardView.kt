package com.sihalakeys.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.util.TypedValue
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View

/**
 * Custom Canvas keyboard renderer designed for zero-lag IME input.
 * Supports Sinhala corner hint badges, press preview popups, repeat backspace,
 * and long-press language switching.
 */
class KeyboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    interface Listener {
        fun onKeyPress(key: KeyDef)
        fun onLangLongPress()
    }

    var listener: Listener? = null
    var showHints: Boolean = true
        set(value) {
            field = value
            invalidate()
        }
    var vibrationEnabled: Boolean = true

    private var theme: ThemePalette = Themes.SIHALA_BLUE
    private var layout: KeyboardLayout? = null
    private var enterLabel: String = "↵"

    private data class KeyRect(val key: KeyDef, val rect: RectF)

    private val keyRects = mutableListOf<KeyRect>()
    private var activeKey: KeyRect? = null
    private var longPressTriggered = false

    private val handler = Handler(Looper.getMainLooper())
    private val repeatBackspace = object : Runnable {
        override fun run() {
            val active = activeKey ?: return
            if (active.key.kind == "backspace") {
                listener?.onKeyPress(active.key)
                handler.postDelayed(this, 60L)
            }
        }
    }
    private val langLongPress = Runnable {
        val active = activeKey ?: return@Runnable
        if (active.key.kind == "lang") {
            longPressTriggered = true
            performHaptic()
            listener?.onLangLongPress()
        }
    }

    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.RIGHT
    }
    private val popupPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val popupTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    private val hGap = dp(4f)
    private val vGap = dp(7f)
    private val cornerRadius = dp(8f)
    private val shadowOffset = dp(2f)

    fun setTheme(palette: ThemePalette) {
        theme = palette
        setBackgroundColor(palette.background)
        invalidate()
    }

    fun setLayout(newLayout: KeyboardLayout) {
        layout = newLayout
        recomputeRects()
        invalidate()
    }

    fun setEnterLabel(label: String) {
        enterLabel = label
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        recomputeRects()
    }

    private fun recomputeRects() {
        keyRects.clear()
        val current = layout ?: return
        if (width <= 0 || height <= 0 || current.rows.isEmpty()) return

        val rowCount = current.rows.size
        val usableHeight = height - paddingTop - paddingBottom - vGap * (rowCount + 1)
        val rowHeight = usableHeight / rowCount

        current.rows.forEachIndexed { rowIndex, row ->
            val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f)
            val usableWidth = width - paddingLeft - paddingRight - hGap * (row.size + 1)
            val top = paddingTop + vGap + rowIndex * (rowHeight + vGap)
            var left = paddingLeft + hGap

            // Center shorter alpha middle row slightly (classic QWERTY ergonomics)
            val isAlphaMiddleRow = current.layer == "alpha" &&
                current.mode != "wijesekera" &&
                rowIndex == 1
            val sideInset = if (isAlphaMiddleRow) dp(12f) else 0f
            val rowUsableWidth = usableWidth - sideInset * 2
            left += sideInset

            for (key in row) {
                val keyW = rowUsableWidth * (key.weight / totalWeight)
                val rect = RectF(left, top, left + keyW, top + rowHeight)
                keyRects.add(KeyRect(key, rect))
                left += keyW + hGap
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val current = layout ?: return

        for (kr in keyRects) {
            val isPressed = kr == activeKey
            val rect = kr.rect
            val k = kr.key

            // Key surface color
            val bgColor = when {
                isPressed -> theme.keyPressedBackground
                k.kind == "enter" -> theme.accent
                k.kind == "shift" && current.shift != "off" -> theme.accent
                k.kind == "char" || k.kind == "space" -> theme.keyBackground
                else -> theme.keySpecialBackground
            }

            // Soft bottom lip shadow
            shadowPaint.color = theme.shadow
            val shadowRect = RectF(rect.left, rect.top + shadowOffset, rect.right, rect.bottom + shadowOffset)
            canvas.drawRoundRect(shadowRect, cornerRadius, cornerRadius, shadowPaint)

            // Key body
            keyPaint.color = bgColor
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, keyPaint)

            // Primary label
            val displayLabel = if (k.kind == "enter") enterLabel else k.label
            val isCompactText = k.kind == "space" || k.kind == "symbols" || k.kind == "symbols2" || k.kind == "alpha"
            textPaint.color = if (k.kind == "enter" || (k.kind == "shift" && current.shift != "off")) {
                theme.background
            } else {
                theme.keyText
            }
            textPaint.textSize = when {
                k.kind == "space" -> sp(12f)
                isCompactText -> sp(13f)
                k.kind == "lang" -> sp(13f)
                displayLabel.length > 2 -> sp(13f)
                else -> sp(19f)
            }
            val textY = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(displayLabel, rect.centerX(), textY, textPaint)

            // Optional Sinhala hint badge (top-right corner)
            if (showHints && !k.hint.isNullOrEmpty()) {
                hintPaint.color = theme.keyHintText
                hintPaint.textSize = sp(10f)
                canvas.drawText(k.hint, rect.right - dp(5f), rect.top + dp(12f), hintPaint)
            }
        }

        // Draw press popup bubble for character keys
        val active = activeKey
        if (active != null && active.key.kind == "char") {
            val r = active.rect
            val popupW = r.width().coerceAtLeast(dp(44f))
            val popupH = dp(48f)
            val popupLeft = (r.centerX() - popupW / 2f).coerceIn(dp(4f), width - popupW - dp(4f))
            val popupTop = (r.top - popupH - dp(6f)).coerceAtLeast(dp(2f))
            val popupRect = RectF(popupLeft, popupTop, popupLeft + popupW, popupTop + popupH)

            popupPaint.color = theme.popupBackground
            canvas.drawRoundRect(popupRect, dp(10f), dp(10f), popupPaint)

            popupTextPaint.color = theme.popupText
            popupTextPaint.textSize = sp(24f)
            val label = if (showHints && !active.key.hint.isNullOrEmpty() && layout?.mode == "phonetic") {
                "${active.key.label} ${active.key.hint}"
            } else {
                active.key.label
            }
            val py = popupRect.centerY() - (popupTextPaint.descent() + popupTextPaint.ascent()) / 2f
            canvas.drawText(label, popupRect.centerX(), py, popupTextPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val hit = findKey(event.x, event.y)
                activeKey = hit
                longPressTriggered = false
                if (hit != null) {
                    performHaptic()
                    if (hit.key.kind == "backspace") {
                        listener?.onKeyPress(hit.key)
                        handler.postDelayed(repeatBackspace, 380L)
                    } else if (hit.key.kind == "lang") {
                        handler.postDelayed(langLongPress, 420L)
                    }
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val hit = findKey(event.x, event.y)
                if (hit != activeKey) {
                    handler.removeCallbacks(repeatBackspace)
                    handler.removeCallbacks(langLongPress)
                    activeKey = hit
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(repeatBackspace)
                handler.removeCallbacks(langLongPress)
                val released = activeKey
                activeKey = null
                if (released != null && !longPressTriggered && released.key.kind != "backspace") {
                    listener?.onKeyPress(released.key)
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(repeatBackspace)
                handler.removeCallbacks(langLongPress)
                activeKey = null
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun findKey(x: Float, y: Float): KeyRect? =
        keyRects.firstOrNull { it.rect.contains(x, y) }

    private fun performHaptic() {
        if (vibrationEnabled) {
            performHapticFeedback(
                HapticFeedbackConstants.KEYBOARD_TAP,
                HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
            )
        }
    }

    private fun dp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)

    private fun sp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)
}
