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
 * FlorisBoard-inspired flat Material 3 Canvas keyboard renderer.
 *
 * Features:
 * - Clean flat keycap geometry with subtle 1dp elevation & crisp sans-serif-medium labels
 * - Sinhala corner hint badges on Singlish/Wijesekera keys
 * - FlorisBoard-style elevated surface preview popup card
 * - Shift active / caps-lock accent indicator bar
 * - Spacebar horizontal glide to move the text cursor left/right
 * - Long-press repeating Backspace & language mode picker
 */
class KeyboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    interface Listener {
        fun onKeyPress(key: KeyDef)
        fun onLangLongPress()
        fun onCursorMove(deltaChars: Int)
    }

    var listener: Listener? = null
    var showHints: Boolean = true
        set(value) {
            field = value
            invalidate()
        }
    var vibrationEnabled: Boolean = true

    private var theme: ThemePalette = Themes.FLORIS_DARK
    private var layout: KeyboardLayout? = null
    private var enterLabel: String = "↵"

    private data class KeyRect(val key: KeyDef, val rect: RectF)

    private val keyRects = mutableListOf<KeyRect>()
    private var activeKey: KeyRect? = null
    private var longPressTriggered = false

    // Spacebar cursor-glide tracking (signature FlorisBoard gesture)
    private var spaceGlideActive = false
    private var spaceLastX = 0f
    private var spaceGlideAccum = 0f
    private val spaceStepPx = dp(16f)

    private val handler = Handler(Looper.getMainLooper())
    private val repeatBackspace = object : Runnable {
        override fun run() {
            val active = activeKey ?: return
            if (active.key.kind == "backspace") {
                listener?.onKeyPress(active.key)
                handler.postDelayed(this, 55L)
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
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(0.75f)
    }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val spaceTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.RIGHT
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val popupPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val popupBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }
    private val popupTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val popupHintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }

    private val hGap = dp(5f)
    private val vGap = dp(8f)
    private val cornerRadius = dp(7.5f)
    private val shadowOffset = dp(1f)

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

            val isAlphaMiddleRow = current.layer == "alpha" &&
                current.mode != "wijesekera" &&
                rowIndex == 1
            val sideInset = if (isAlphaMiddleRow) dp(14f) else 0f
            val rowUsableWidth = usableWidth - sideInset * 2
            var left = paddingLeft + hGap + sideInset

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
            val isEnter = k.kind == "enter"
            val isShiftActive = k.kind == "shift" && current.shift != "off"
            val isSpace = k.kind == "space"
            val isSpecial = k.kind != "char" && !isSpace && !isEnter

            // FlorisBoard rounded pill for Enter, soft rounded keycap for everything else
            val radius = if (isEnter) rect.height() / 2.6f else cornerRadius

            val bgColor = when {
                isPressed && isEnter -> theme.accent
                isPressed -> theme.keyPressedBackground
                isEnter -> theme.accent
                isShiftActive -> theme.accentSoft
                isSpecial -> theme.keySpecialBackground
                else -> theme.keyBackground
            }

            // Very subtle 1dp elevation under keys (flat Material 3 look)
            if (!isPressed && !isEnter) {
                shadowPaint.color = theme.shadow
                val shadowRect = RectF(rect.left, rect.top + shadowOffset, rect.right, rect.bottom + shadowOffset)
                canvas.drawRoundRect(shadowRect, radius, radius, shadowPaint)
            }

            // Key fill + subtle hairline border
            keyPaint.color = bgColor
            canvas.drawRoundRect(rect, radius, radius, keyPaint)

            if (!isEnter && !isShiftActive) {
                borderPaint.color = theme.keyBorder
                canvas.drawRoundRect(rect, radius, radius, borderPaint)
            }

            // Label color & size
            val displayLabel = if (isEnter) enterLabel else k.label
            if (isSpace) {
                val spaceLabel = when (current.mode) {
                    "phonetic" -> if (spaceGlideActive) "‹  Cursor  ›" else "සිංහල • Singlish"
                    "wijesekera" -> if (spaceGlideActive) "‹  Cursor  ›" else "සිංහල • විජේසේකර"
                    else -> if (spaceGlideActive) "‹  Cursor  ›" else "English"
                }
                spaceTextPaint.color = if (spaceGlideActive) theme.accent else theme.spacebarText
                spaceTextPaint.textSize = sp(11.5f)
                val ty = rect.centerY() - (spaceTextPaint.descent() + spaceTextPaint.ascent()) / 2f
                canvas.drawText(spaceLabel, rect.centerX(), ty, spaceTextPaint)
            } else {
                textPaint.color = when {
                    isEnter -> theme.onAccent
                    isShiftActive -> theme.accent
                    else -> theme.keyText
                }
                textPaint.textSize = when {
                    k.kind == "symbols" || k.kind == "symbols2" || k.kind == "alpha" -> sp(13f)
                    k.kind == "lang" -> sp(12.5f)
                    k.kind == "emoji" -> sp(18f)
                    k.kind == "backspace" -> sp(18f)
                    k.kind == "shift" -> sp(18f)
                    isEnter && displayLabel.length > 2 -> sp(12.5f)
                    isEnter -> sp(19f)
                    displayLabel.length > 2 -> sp(13f)
                    else -> sp(20f)
                }
                val hasHint = showHints && !k.hint.isNullOrEmpty()
                val verticalShift = if (hasHint) dp(3f) else 0f
                val ty = rect.centerY() + verticalShift - (textPaint.descent() + textPaint.ascent()) / 2f
                canvas.drawText(displayLabel, rect.centerX(), ty, textPaint)
            }

            // FlorisBoard-style Shift Lock indicator bar beneath arrow
            if (isShiftActive) {
                accentPaint.color = theme.accent
                val barW = if (current.shift == "lock") rect.width() * 0.44f else rect.width() * 0.22f
                val barH = dp(2.5f)
                val barTop = rect.bottom - dp(7f)
                val barRect = RectF(rect.centerX() - barW / 2f, barTop, rect.centerX() + barW / 2f, barTop + barH)
                canvas.drawRoundRect(barRect, barH, barH, accentPaint)
            }

            // Subtle corner hint badge (Sinhala sound or Shift char)
            if (showHints && !k.hint.isNullOrEmpty()) {
                hintPaint.color = theme.keyHintText
                hintPaint.textSize = sp(9.5f)
                canvas.drawText(k.hint, rect.right - dp(4.5f), rect.top + dp(11.5f), hintPaint)
            }
        }

        // FlorisBoard-style clean elevated preview popup above pressed character key
        val active = activeKey
        if (active != null && active.key.kind == "char") {
            val r = active.rect
            val popupW = (r.width() * 1.25f).coerceAtLeast(dp(46f))
            val popupH = dp(52f)
            val popupLeft = (r.centerX() - popupW / 2f).coerceIn(dp(4f), width - popupW - dp(4f))
            val popupTop = (r.top - popupH - dp(8f)).coerceAtLeast(dp(2f))
            val popupRect = RectF(popupLeft, popupTop, popupLeft + popupW, popupTop + popupH)

            // Soft drop shadow
            shadowPaint.color = if (theme.isDark) 0x66000000 else 0x26000000
            val pShadow = RectF(popupRect.left, popupRect.top + dp(2f), popupRect.right, popupRect.bottom + dp(2f))
            canvas.drawRoundRect(pShadow, dp(10f), dp(10f), shadowPaint)

            popupPaint.color = theme.popupBackground
            canvas.drawRoundRect(popupRect, dp(10f), dp(10f), popupPaint)
            popupBorderPaint.color = theme.popupBorder
            canvas.drawRoundRect(popupRect, dp(10f), dp(10f), popupBorderPaint)

            val hintText = active.key.hint
            val showSubHint = showHints && !hintText.isNullOrEmpty() && layout?.mode == "phonetic"
            popupTextPaint.color = theme.popupText
            popupTextPaint.textSize = sp(24f)
            val mainY = if (showSubHint) {
                popupRect.centerY() - dp(4f) - (popupTextPaint.descent() + popupTextPaint.ascent()) / 2f
            } else {
                popupRect.centerY() - (popupTextPaint.descent() + popupTextPaint.ascent()) / 2f
            }
            canvas.drawText(active.key.label, popupRect.centerX(), mainY, popupTextPaint)

            if (showSubHint && hintText != null) {
                popupHintPaint.color = theme.accent
                popupHintPaint.textSize = sp(11f)
                canvas.drawText(hintText, popupRect.centerX(), popupRect.bottom - dp(6f), popupHintPaint)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val hit = findKey(event.x, event.y)
                activeKey = hit
                longPressTriggered = false
                spaceGlideActive = false
                spaceLastX = event.x
                spaceGlideAccum = 0f
                if (hit != null) {
                    performHaptic()
                    if (hit.key.kind == "backspace") {
                        listener?.onKeyPress(hit.key)
                        handler.postDelayed(repeatBackspace, 360L)
                    } else if (hit.key.kind == "lang") {
                        handler.postDelayed(langLongPress, 420L)
                    }
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val currentActive = activeKey
                if (currentActive != null && currentActive.key.kind == "space") {
                    val dx = event.x - spaceLastX
                    spaceLastX = event.x
                    spaceGlideAccum += dx
                    if (!spaceGlideActive && kotlin.math.abs(spaceGlideAccum) >= dp(14f)) {
                        spaceGlideActive = true
                        performHaptic()
                        invalidate()
                    }
                    if (spaceGlideActive) {
                        val steps = (spaceGlideAccum / spaceStepPx).toInt()
                        if (steps != 0) {
                            spaceGlideAccum -= steps * spaceStepPx
                            listener?.onCursorMove(steps)
                        }
                    }
                    return true
                }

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
                val wasGlide = spaceGlideActive
                activeKey = null
                spaceGlideActive = false
                if (released != null && !longPressTriggered && !wasGlide && released.key.kind != "backspace") {
                    listener?.onKeyPress(released.key)
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(repeatBackspace)
                handler.removeCallbacks(langLongPress)
                activeKey = null
                spaceGlideActive = false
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
