package com.prismcalc

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import java.math.BigDecimal
import java.util.Locale
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.tanh

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(8, 11, 20)
        window.navigationBarColor = Color.rgb(8, 11, 20)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        setContentView(CalculatorView(this))
    }
}

private data class HitTarget(val bounds: RectF, val action: String)
private data class HistoryEntry(val expression: String, val result: String)

private class CalculatorView(context: Context) : View(context) {
    private val targets = mutableListOf<HitTarget>()
    private var unit = resources.displayMetrics.density
    private var expression = ""
    private var result = "0"
    private var errorText = ""
    private var answer = 0.0
    private var memory = 0.0
    private var radians = false
    private var functionPage = 0
    private var historyVisible = false
    private var justEvaluated = false
    private var themeIndex = 0
    private val history = mutableListOf<HistoryEntry>()
    private val accents = intArrayOf(Color.rgb(57, 232, 255), Color.rgb(157, 126, 255), Color.rgb(126, 242, 174))
    private val secondary = intArrayOf(Color.rgb(139, 126, 255), Color.rgb(255, 112, 190), Color.rgb(76, 190, 255))
    private val background = Color.rgb(8, 11, 20)
    private val panel = Color.rgb(15, 22, 36)
    private val panel2 = Color.rgb(20, 29, 47)
    private val white = Color.rgb(239, 246, 255)
    private val muted = Color.rgb(133, 151, 176)

    init {
        isFocusable = true
        contentDescription = "Scientific calculator. Tap keys to enter expressions. Tap the result to copy it."
    }

    private val accent: Int get() = accents[themeIndex]
    private val accent2: Int get() = secondary[themeIndex]

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        unit = if (width > height) min(width / 740f, height / 390f) else min(width / 390f, height / 650f)
        if (unit <= 0f) unit = 1f
        drawBackground(canvas)
        targets.clear()
        if (width > height) drawLandscape(canvas) else drawPortrait(canvas)
        if (historyVisible) drawHistoryOverlay(canvas)
    }

    private fun u(value: Float): Float = value * unit

    private fun drawBackground(canvas: Canvas) {
        canvas.drawColor(background)
        val glow = Paint(Paint.ANTI_ALIAS_FLAG)
        glow.shader = RadialGradient(
            width * 0.18f, height * 0.05f, max(width, height) * 0.72f,
            intArrayOf(withAlpha(accent, 42), withAlpha(accent2, 18), Color.TRANSPARENT),
            floatArrayOf(0f, 0.48f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), glow)
        glow.shader = RadialGradient(
            width * 0.92f, height * 0.78f, max(width, height) * 0.48f,
            intArrayOf(withAlpha(accent2, 23), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), glow)
        val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(12, 155, 190, 220)
            strokeWidth = 1f
        }
        val step = u(32f)
        var x = 0f
        while (x < width) {
            canvas.drawLine(x, 0f, x, height.toFloat(), grid)
            x += step
        }
        var y = 0f
        while (y < height) {
            canvas.drawLine(0f, y, width.toFloat(), y, grid)
            y += step
        }
    }

    private fun drawPortrait(canvas: Canvas) {
        val w = width / unit
        val h = height / unit
        drawHeader(canvas, 18f, 17f, w - 36f)
        val displayTop = 70f
        val displayHeight = min(168f, h * 0.245f)
        drawDisplay(canvas, 18f, displayTop, w - 36f, displayHeight)
        val chipTop = displayTop + displayHeight + 12f
        drawChips(canvas, 18f, chipTop, w - 36f, 30f)
        val keyTop = chipTop + 43f
        val bottom = h - 15f
        val gap = 8f
        val rowHeight = min(66f, (bottom - keyTop - gap * 5f) / 6f)
        val keyWidth = (w - 36f - gap * 4f) / 5f
        drawKeyGrid(canvas, 18f, keyTop, keyWidth, rowHeight, gap)
    }

    private fun drawLandscape(canvas: Canvas) {
        val w = width / unit
        val h = height / unit
        drawHeader(canvas, 20f, 17f, 230f)
        drawDisplay(canvas, 20f, 70f, 230f, 194f)
        drawChips(canvas, 20f, 280f, 230f, 28f)
        val left = 270f
        val gap = 8f
        val keyWidth = (w - left - 20f - gap * 4f) / 5f
        val keyHeight = (h - 48f - gap * 5f) / 6f
        drawKeyGrid(canvas, left, 24f, keyWidth, keyHeight, gap)
    }

    private fun drawHeader(canvas: Canvas, x: Float, y: Float, availableWidth: Float) {
        val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = u(2f)
            color = accent
        }
        canvas.drawCircle(u(x + 13f), u(y + 13f), u(10f), iconPaint)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent2 }
        canvas.drawCircle(u(x + 13f), u(y + 13f), u(3f), dot)
        drawText(canvas, "CALCULATOR", u(x + 32f), u(y + 12f), u(15f), white, bold = true)
        drawText(canvas, "SCIENTIFIC ENGINE", u(x + 32f), u(y + 27f), u(8f), muted, bold = true)
        val themeRect = RectF(u(x + availableWidth - 68f), u(y + 1f), u(x + availableWidth), u(y + 27f))
        drawChip(canvas, themeRect, "THEME", accent2)
        targets.add(HitTarget(themeRect, "chip:theme"))
    }

    private fun drawDisplay(canvas: Canvas, x: Float, y: Float, widthValue: Float, heightValue: Float) {
        val rect = RectF(u(x), u(y), u(x + widthValue), u(y + heightValue))
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(Color.rgb(19, 30, 48), Color.rgb(13, 19, 32), Color.rgb(17, 22, 39)),
                null, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(rect, u(20f), u(20f), fill)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = u(1f)
            color = withAlpha(accent, 115)
        }
        canvas.drawRoundRect(rect, u(20f), u(20f), border)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(rect.left + u(18f), rect.top, rect.right - u(18f), rect.top,
                intArrayOf(Color.TRANSPARENT, withAlpha(accent, 190), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP)
            strokeWidth = u(1.2f)
        }
        canvas.drawLine(rect.left + u(18f), rect.top + u(1f), rect.right - u(18f), rect.top + u(1f), line)
        drawText(canvas, "EXPRESSION", rect.left + u(18f), rect.top + u(25f), u(8f), muted, bold = true)
        val displayExpression = prettyExpression(expression)
        drawText(canvas, if (displayExpression.isEmpty()) "0" else fitText(displayExpression, widthValue - 36f, 14f),
            rect.left + u(18f), rect.top + u(57f), u(14f), white)
        drawText(canvas, if (errorText.isNotEmpty()) errorText.uppercase(Locale.US) else "LIVE RESULT",
            rect.left + u(18f), rect.bottom - u(23f), u(8f), if (errorText.isNotEmpty()) Color.rgb(255, 117, 145) else muted, bold = true)
        drawText(canvas, result, rect.right - u(18f), rect.bottom - u(21f),
            u(if (result.length > 12) 22f else 30f), if (errorText.isNotEmpty()) Color.rgb(255, 117, 145) else accent,
            align = Paint.Align.RIGHT, bold = true)
        drawText(canvas, "TAP RESULT TO COPY", rect.right - u(18f), rect.top + u(24f), u(7f), muted, align = Paint.Align.RIGHT)
        targets.add(HitTarget(RectF(rect.left + u(12f), rect.top + u(65f), rect.right - u(12f), rect.bottom), "copy"))
    }

    private fun drawChips(canvas: Canvas, x: Float, y: Float, widthValue: Float, heightValue: Float) {
        val gap = 5f
        val chipWidth = (widthValue - gap * 4f) / 5f
        val pageLabel = listOf("STD", "INV", "HYP", "MORE")[functionPage]
        val labels = listOf(if (radians) "RAD" else "DEG", pageLabel, "M+", "MR", "HIST")
        val actions = listOf("chip:angle", "chip:sci", "chip:memadd", "chip:memrecall", "chip:history")
        for (i in labels.indices) {
            val left = x + i * (chipWidth + gap)
            val rect = RectF(u(left), u(y), u(left + chipWidth), u(y + heightValue))
            val tint = if (i == 0 || i == 1) accent else if (i == 4) accent2 else muted
            drawChip(canvas, rect, labels[i], tint)
            targets.add(HitTarget(rect, actions[i]))
        }
    }

    private fun drawChip(canvas: Canvas, rect: RectF, label: String, tint: Int) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(22, 31, 48) }
        canvas.drawRoundRect(rect, u(10f), u(10f), fill)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = u(0.8f)
            color = withAlpha(tint, 145)
        }
        canvas.drawRoundRect(rect, u(10f), u(10f), stroke)
        drawText(canvas, label, rect.centerX(), rect.centerY() + u(3f), u(8.5f), tint,
            align = Paint.Align.CENTER, bold = true)
    }

    private fun drawKeyGrid(canvas: Canvas, x: Float, y: Float, keyWidth: Float, keyHeight: Float, gap: Float) {
        val functionRow = when (functionPage) {
            1 -> listOf("asin", "acos", "atan", "exp", "e")
            2 -> listOf("sinh", "cosh", "tanh", "cbrt", "!")
            3 -> listOf("floor", "ceil", "round", "abs", "%")
            else -> listOf("sin", "cos", "tan", "ln", "log")
        }
        val rows = listOf(
            listOf("AC", "DEL", "(", ")", "÷"),
            functionRow,
            listOf("7", "8", "9", "×", "√"),
            listOf("4", "5", "6", "−", "xʸ"),
            listOf("1", "2", "3", "+", "π"),
            listOf("±", "0", ".", "Ans", "=")
        )
        for (row in rows.indices) {
            for (column in rows[row].indices) {
                val label = rows[row][column]
                val left = x + column * (keyWidth + gap)
                val top = y + row * (keyHeight + gap)
                val rect = RectF(u(left), u(top), u(left + keyWidth), u(top + keyHeight))
                drawKey(canvas, rect, label)
                targets.add(HitTarget(rect, "key:" + label))
            }
        }
    }

    private fun drawKey(canvas: Canvas, rect: RectF, label: String) {
        val isEquals = label == "="
        val isUtility = label == "AC" || label == "DEL"
        val isFunction = label in listOf("sin", "cos", "tan", "ln", "log", "asin", "acos", "atan", "exp", "e", "sinh", "cosh", "tanh", "cbrt", "floor", "ceil", "round", "abs", "!", "%", "(", ")", "√", "π", "Ans", "xʸ", "±")
        val fillColor = when {
            isEquals -> withAlpha(accent, 245)
            isUtility -> Color.rgb(48, 29, 48)
            isFunction -> Color.rgb(24, 29, 49)
            label in listOf("÷", "×", "−", "+") -> Color.rgb(20, 43, 54)
            else -> Color.rgb(17, 25, 40)
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
        canvas.drawRoundRect(rect, u(14f), u(14f), fill)
        val outlineColor = when {
            isEquals -> Color.WHITE
            isUtility -> Color.rgb(255, 128, 168)
            isFunction -> withAlpha(accent2, 115)
            label in listOf("÷", "×", "−", "+") -> withAlpha(accent, 150)
            else -> Color.argb(38, 155, 183, 210)
        }
        val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = u(if (isEquals) 1.2f else 0.8f)
            color = outlineColor
        }
        canvas.drawRoundRect(rect, u(14f), u(14f), outline)
        val textColor = when {
            isEquals -> Color.rgb(7, 18, 28)
            isUtility -> Color.rgb(255, 151, 185)
            isFunction -> accent2
            label in listOf("÷", "×", "−", "+") -> accent
            else -> white
        }
        val fontSize = if (label.length > 3) 11f else if (label in listOf("sin", "cos", "tan", "ln", "log", "Ans", "asin", "acos", "atan")) 13f else 19f
        drawText(canvas, label, rect.centerX(), rect.centerY() + u(fontSize * 0.34f), u(fontSize),
            textColor, align = Paint.Align.CENTER, bold = isEquals || isUtility || label in listOf("÷", "×", "−", "+"))
    }

    private fun drawHistoryOverlay(canvas: Canvas) {
        val w = width / unit
        val h = height / unit
        val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 4, 7, 14) }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), shade)
        val left = if (width > height) 35f else 18f
        val top = if (width > height) 28f else 38f
        val panelWidth = w - left * 2f
        val panelHeight = h - top * 2f
        val rect = RectF(u(left), u(top), u(left + panelWidth), u(top + panelHeight))
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = panel }
        canvas.drawRoundRect(rect, u(20f), u(20f), fill)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = u(1f)
            color = withAlpha(accent, 170)
        }
        canvas.drawRoundRect(rect, u(20f), u(20f), stroke)
        drawText(canvas, "CALCULATION HISTORY", rect.left + u(20f), rect.top + u(30f), u(13f), white, bold = true)
        drawText(canvas, history.size.toString() + " SAVED RESULTS", rect.left + u(20f), rect.top + u(47f), u(8f), muted)
        val backRect = RectF(rect.right - u(88f), rect.top + u(14f), rect.right - u(18f), rect.top + u(42f))
        drawChip(canvas, backRect, "CLOSE", accent)
        targets.add(HitTarget(backRect, "chip:closehistory"))
        val clearRect = RectF(rect.right - u(88f), rect.top + u(50f), rect.right - u(18f), rect.top + u(78f))
        drawChip(canvas, clearRect, "CLEAR", Color.rgb(255, 132, 170))
        targets.add(HitTarget(clearRect, "chip:clearhistory"))
        if (history.isEmpty()) {
            drawText(canvas, "No calculations yet", rect.centerX(), rect.centerY(), u(13f), muted, align = Paint.Align.CENTER)
            return
        }
        val rowTop = rect.top + u(94f)
        val available = rect.bottom - rowTop - u(16f)
        val rowHeight = min(u(62f), available / min(history.size, 7))
        val visible = min(history.size, max(1, (available / max(1f, rowHeight)).toInt()))
        for (i in 0 until visible) {
            val entry = history[i]
            val y = rowTop + i * rowHeight
            val rowRect = RectF(rect.left + u(14f), y, rect.right - u(14f), y + rowHeight - u(6f))
            val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = panel2 }
            canvas.drawRoundRect(rowRect, u(11f), u(11f), rowPaint)
            drawText(canvas, fitText(prettyExpression(entry.expression), panelWidth - 130f, 10f),
                rowRect.left + u(12f), rowRect.top + u(19f), u(10f), muted)
            drawText(canvas, entry.result, rowRect.right - u(12f), rowRect.centerY() + u(5f),
                u(15f), accent, align = Paint.Align.RIGHT, bold = true)
            targets.add(HitTarget(rowRect, "history:" + i))
        }
    }

    private fun drawText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        size: Float,
        color: Int,
        align: Paint.Align = Paint.Align.LEFT,
        bold: Boolean = false
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            textAlign = align
            typeface = Typeface.create(if (bold) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
        }
        canvas.drawText(text, x, y, paint)
    }

    private fun withAlpha(color: Int, alpha: Int): Int = Color.argb(
        alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color)
    )

    private fun fitText(text: String, maxWidth: Float, baseSize: Float): String {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = u(baseSize) }
        if (paint.measureText(text) <= u(maxWidth)) return text
        var shortened = text
        while (shortened.length > 2 && paint.measureText(shortened + "…") > u(maxWidth)) {
            shortened = shortened.drop(1)
        }
        return "…" + shortened
    }

    private fun prettyExpression(value: String): String = value
        .replace("pi", "π")
        .replace("ans", "Ans")
        .replace("mem", "M")
        .replace("*", "×")
        .replace("/", "÷")
        .replace("-", "−")

    private fun handleAction(action: String) {
        when {
            action.startsWith("key:") -> handleKey(action.removePrefix("key:"))
            action == "chip:angle" -> radians = !radians
            action == "chip:sci" -> functionPage = (functionPage + 1) % 4
            action == "chip:memadd" -> {
                memory += answer
                showToast("Added to memory")
            }
            action == "chip:memrecall" -> insert("mem")
            action == "chip:history" -> historyVisible = true
            action == "chip:theme" -> themeIndex = (themeIndex + 1) % accents.size
            action == "chip:closehistory" -> historyVisible = false
            action == "chip:clearhistory" -> history.clear()
            action == "copy" -> copyResult()
            action.startsWith("history:") -> {
                val index = action.substringAfter(":").toIntOrNull() ?: -1
                if (index in history.indices) {
                    expression = history[index].expression
                    result = history[index].result
                    errorText = ""
                    justEvaluated = true
                    historyVisible = false
                }
            }
        }
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        invalidate()
    }

    private fun handleKey(key: String) {
        when (key) {
            "AC" -> {
                expression = ""
                result = "0"
                errorText = ""
                justEvaluated = false
            }
            "DEL" -> {
                if (expression.isNotEmpty()) {
                    val functions = listOf("asin(", "acos(", "atan(", "sinh(", "cosh(", "tanh(", "sqrt(", "cbrt(", "floor(", "ceil(", "round(", "abs(", "exp(", "sin(", "cos(", "tan(", "log(", "ln(")
                    val function = functions.firstOrNull { expression.endsWith(it) }
                    expression = if (function != null) expression.dropLast(function.length) else expression.dropLast(1)
                }
                errorText = ""
                justEvaluated = false
            }
            "=" -> calculate()
            "±" -> {
                if (expression.isEmpty()) expression = "-"
                else if (expression.startsWith("-(") && expression.endsWith(")")) expression = expression.substring(2, expression.length - 1)
                else expression = "-(" + expression + ")"
                justEvaluated = false
            }
            "√" -> insert("sqrt(")
            "xʸ" -> insert("^")
            "π" -> insert("pi")
            "Ans" -> insert("ans")
            "sin", "cos", "tan", "ln", "log", "asin", "acos", "atan", "exp", "sinh", "cosh", "tanh", "cbrt", "floor", "ceil", "round", "abs" -> insert(key + "(")
            else -> insert(when (key) {
                "×" -> "*"
                "÷" -> "/"
                "−" -> "-"
                else -> key
            })
        }
    }

    private fun insert(value: String) {
        if (justEvaluated && (value.firstOrNull()?.isDigit() == true || value == "." || value.endsWith("("))) {
            expression = ""
        } else if (justEvaluated && expression.isNotEmpty()) {
            expression = "ans"
        }
        expression += value
        errorText = ""
        justEvaluated = false
    }

    private fun calculate() {
        if (expression.isBlank()) return
        try {
            val computed = ExpressionParser(expression, radians, answer, memory).parse()
            result = formatNumber(computed)
            answer = computed
            errorText = ""
            history.add(0, HistoryEntry(expression, result))
            if (history.size > 50) history.removeAt(history.lastIndex)
            justEvaluated = true
        } catch (exception: Exception) {
            result = "Error"
            errorText = exception.message ?: "Invalid expression"
            justEvaluated = false
        }
    }

    private fun formatNumber(value: Double): String {
        if (!value.isFinite()) return "Error"
        if (value == 0.0) return "0"
        return if (abs(value) >= 1.0e12 || abs(value) < 1.0e-8) {
            String.format(Locale.US, "%.8g", value)
        } else {
            BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
        }
    }

    private fun copyResult() {
        if (result == "Error") return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Calculator result", result))
        showToast("Result copied")
    }

    private fun showToast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            val target = targets.asReversed().firstOrNull { it.bounds.contains(event.x, event.y) }
            if (target != null) {
                handleAction(target.action)
                return true
            }
        }
        return true
    }
}

private class ExpressionParser(
    private val source: String,
    private val radians: Boolean,
    private val answer: Double,
    private val memory: Double
) {
    private var position = 0

    fun parse(): Double {
        val value = parseAdditive()
        skipSpaces()
        if (position != source.length) throw IllegalArgumentException("Unexpected input")
        if (!value.isFinite()) throw IllegalArgumentException("Result is not a real number")
        return value
    }

    private fun parseAdditive(): Double {
        var value = parseMultiplicative()
        while (true) {
            skipSpaces()
            when (peek()) {
                '+' -> {
                    position++
                    value += parseMultiplicative()
                }
                '-' -> {
                    position++
                    value -= parseMultiplicative()
                }
                else -> return value
            }
        }
    }

    private fun parseMultiplicative(): Double {
        var value = parseUnary()
        while (true) {
            skipSpaces()
            when (peek()) {
                '*' -> {
                    position++
                    value *= parseUnary()
                }
                '/' -> {
                    position++
                    val divisor = parseUnary()
                    if (abs(divisor) < 1.0e-15) throw IllegalArgumentException("Cannot divide by zero")
                    value /= divisor
                }
                '(' -> value *= parseUnary()
                else -> {
                    val next = peek()
                    if (next != null && next.isLetter()) value *= parseUnary() else return value
                }
            }
        }
    }

    private fun parseUnary(): Double {
        skipSpaces()
        return when (peek()) {
            '+' -> {
                position++
                parseUnary()
            }
            '-' -> {
                position++
                -parseUnary()
            }
            else -> parsePower()
        }
    }

    private fun parsePower(): Double {
        var value = parsePostfix()
        skipSpaces()
        if (peek() == '^') {
            position++
            value = value.pow(parseUnary())
        }
        return value
    }

    private fun parsePostfix(): Double {
        var value = parsePrimary()
        while (true) {
            skipSpaces()
            when (peek()) {
                '%' -> {
                    position++
                    value /= 100.0
                }
                '!' -> {
                    position++
                    value = factorial(value)
                }
                else -> return value
            }
        }
    }

    private fun parsePrimary(): Double {
        skipSpaces()
        val current = peek() ?: throw IllegalArgumentException("Expression is incomplete")
        if (current == '(') {
            position++
            val value = parseAdditive()
            expect(')')
            return value
        }
        if (current.isDigit() || current == '.') return parseNumber()
        if (current.isLetter()) {
            val name = parseIdentifier()
            skipSpaces()
            if (peek() == '(') {
                position++
                val argument = parseAdditive()
                expect(')')
                return applyFunction(name, argument)
            }
            return when (name) {
                "pi" -> Math.PI
                "e" -> Math.E
                "ans" -> answer
                "mem" -> memory
                else -> throw IllegalArgumentException("Unknown value: " + name)
            }
        }
        throw IllegalArgumentException("Unexpected character")
    }

    private fun parseNumber(): Double {
        val start = position
        var hasDigit = false
        while (position < source.length && source[position].isDigit()) {
            hasDigit = true
            position++
        }
        if (position < source.length && source[position] == '.') {
            position++
            while (position < source.length && source[position].isDigit()) {
                hasDigit = true
                position++
            }
        }
        if (!hasDigit) throw IllegalArgumentException("Invalid number")
        if (position < source.length && (source[position] == 'e' || source[position] == 'E')) {
            val exponentStart = position
            position++
            if (position < source.length && (source[position] == '+' || source[position] == '-')) position++
            val digitsStart = position
            while (position < source.length && source[position].isDigit()) position++
            if (digitsStart == position) position = exponentStart
        }
        return source.substring(start, position).toDouble()
    }

    private fun parseIdentifier(): String {
        val start = position
        while (position < source.length && source[position].isLetter()) position++
        return source.substring(start, position).lowercase(Locale.US)
    }

    private fun applyFunction(name: String, value: Double): Double {
        val angle = if (radians) value else Math.toRadians(value)
        return when (name) {
            "sin" -> sin(angle)
            "cos" -> cos(angle)
            "tan" -> {
                if (abs(cos(angle)) < 1.0e-14) throw IllegalArgumentException("Tangent is undefined here")
                tan(angle)
            }
            "asin" -> {
                val answerValue = asin(value)
                if (radians) answerValue else Math.toDegrees(answerValue)
            }
            "acos" -> {
                val answerValue = acos(value)
                if (radians) answerValue else Math.toDegrees(answerValue)
            }
            "atan" -> {
                val answerValue = atan(value)
                if (radians) answerValue else Math.toDegrees(answerValue)
            }
            "sinh" -> sinh(value)
            "cosh" -> cosh(value)
            "tanh" -> tanh(value)
            "sqrt" -> sqrt(value)
            "cbrt" -> Math.cbrt(value)
            "abs" -> abs(value)
            "ln" -> ln(value)
            "log" -> log10(value)
            "exp" -> kotlin.math.exp(value)
            "floor" -> floor(value)
            "ceil" -> ceil(value)
            "round" -> round(value)
            else -> throw IllegalArgumentException("Unknown function: " + name)
        }
    }

    private fun factorial(value: Double): Double {
        if (value < 0.0 || value > 170.0 || value % 1.0 != 0.0) {
            throw IllegalArgumentException("Factorial needs an integer from 0 to 170")
        }
        var output = 1.0
        var factor = 2
        while (factor <= value.toInt()) {
            output *= factor.toDouble()
            factor++
        }
        return output
    }

    private fun expect(character: Char) {
        skipSpaces()
        if (peek() != character) throw IllegalArgumentException("Missing closing parenthesis")
        position++
    }

    private fun peek(): Char? = if (position < source.length) source[position] else null

    private fun skipSpaces() {
        while (position < source.length && source[position].isWhitespace()) position++
    }
}
