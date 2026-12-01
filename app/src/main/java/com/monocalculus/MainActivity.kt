package com.monocalculus

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.*

private data class GraphExpression(val text: String, val color: Int)

class MainActivity : Activity() {
    private val expressions = mutableListOf("sin(x)")
    private lateinit var graph: GraphView
    private lateinit var expressionList: LinearLayout
    private lateinit var hint: TextView
    private var focusedExpression: EditText? = null
    private val colors = listOf(0xFF2463EB.toInt(), 0xFFE05A47.toInt(), 0xFF15966A.toInt(), 0xFF9256C9.toInt(), 0xFFCE8A18.toInt())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = 0xFF172033.toInt()
        window.navigationBarColor = 0xFFF4F6FA.toInt()
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFF4F6FA.toInt())
        }

        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), 0, dp(14), 0)
            setBackgroundColor(0xFF172033.toInt())
        }
        val brand = TextView(this).apply {
            text = "MONO CALCULUS"
            textSize = 17f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = 0.06f
            setTextColor(0xFFFFFFFF.toInt())
        }
        val offline = TextView(this).apply {
            text = "  OFFLINE"
            textSize = 9f
            letterSpacing = 0.08f
            setTextColor(0xFFB8C5D9.toInt())
        }
        toolbar.addView(brand)
        toolbar.addView(offline)
        root.addView(toolbar, LinearLayout.LayoutParams(-1, dp(54)))

        graph = GraphView(this)
        root.addView(graph, LinearLayout.LayoutParams(-1, 0, 1.25f))

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFF4F6FA.toInt())
            setPadding(dp(14), dp(10), dp(14), dp(8))
        }
        val panelHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val panelTitle = TextView(this).apply {
            text = "ВЫРАЖЕНИЯ"
            textSize = 11f
            letterSpacing = 0.09f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF657187.toInt())
        }
        val add = TextView(this).apply {
            text = "+ Добавить"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF2463EB.toInt())
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(7), dp(8), dp(7))
            setOnClickListener {
                expressions.add("x^2")
                rebuildExpressionRows()
            }
        }
        panelHeader.addView(panelTitle, LinearLayout.LayoutParams(0, -2, 1f))
        panelHeader.addView(add)
        panel.addView(panelHeader)

        val listScroll = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        }
        expressionList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        listScroll.addView(expressionList)
        panel.addView(listScroll, LinearLayout.LayoutParams(-1, 0, 1f))

        hint = TextView(this).apply {
            text = "Перетаскивай график · своди пальцы, чтобы изменить масштаб"
            textSize = 10f
            setTextColor(0xFF7C8798.toInt())
            setPadding(dp(2), dp(5), dp(2), 0)
        }
        panel.addView(hint)
        root.addView(panel, LinearLayout.LayoutParams(-1, 0, 0.9f))

        root.addView(buildKeypad(), LinearLayout.LayoutParams(-1, dp(48)))
        setContentView(root)
        rebuildExpressionRows()
    }

    private fun rebuildExpressionRows() {
        expressionList.removeAllViews()
        expressions.forEachIndexed { index, initial ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), dp(4), dp(5), dp(4))
                background = rounded(0xFFFFFFFF.toInt(), 10)
            }
            val dot = TextView(this).apply {
                text = "●"
                textSize = 17f
                setTextColor(colors[index % colors.size])
                gravity = Gravity.CENTER
            }
            row.addView(dot, LinearLayout.LayoutParams(dp(28), dp(42)))

            val input = EditText(this).apply {
                setText(initial)
                textSize = 16f
                setSingleLine(true)
                setTextColor(0xFF202A3A.toInt())
                setHintTextColor(0xFF9AA4B3.toInt())
                hint = "Например, cos(x)"
                background = null
                setPadding(dp(5), 0, dp(4), 0)
                showSoftInputOnFocus = true
            }
            input.setOnFocusChangeListener { _, hasFocus -> if (hasFocus) focusedExpression = input }
            row.addView(input, LinearLayout.LayoutParams(0, dp(42), 1f))

            val remove = TextView(this).apply {
                text = "×"
                textSize = 23f
                setTextColor(0xFF8792A3.toInt())
                gravity = Gravity.CENTER
                setOnClickListener {
                    if (expressions.size > 1) {
                        expressions.removeAt(index)
                        rebuildExpressionRows()
                    } else {
                        expressions[0] = ""
                        rebuildExpressionRows()
                    }
                }
            }
            row.addView(remove, LinearLayout.LayoutParams(dp(34), dp(42)))
            expressionList.addView(row, LinearLayout.LayoutParams(-1, dp(50)).apply {
                bottomMargin = dp(5)
            })

            input.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    expressions[index] = s?.toString() ?: ""
                    updateGraph()
                }
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
        updateGraph()
    }

    private fun updateGraph() {
        graph.setExpressions(expressions.mapIndexedNotNull { index, text ->
            if (text.isBlank()) null else GraphExpression(text, colors[index % colors.size])
        })
    }

    private fun buildKeypad(): HorizontalScrollView {
        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(0xFFFFFFFF.toInt())
        }
        val keys = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        listOf("x", " + ", " − ", " × ", " ÷ ", "^", "(", ")", "sin(", "cos(", "sqrt(", "π", "e").forEach { key ->
            val button = TextView(this).apply {
                text = key
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(0xFF344158.toInt())
                gravity = Gravity.CENTER
                background = rounded(0xFFF0F3F8.toInt(), 8)
                setPadding(dp(13), dp(7), dp(13), dp(7))
                setOnClickListener {
                    val target = focusedExpression
                    if (target != null) {
                        val insert = when (key) {
                            " + " -> "+"
                            " − " -> "-"
                            " × " -> "*"
                            " ÷ " -> "/"
                            "π" -> "pi"
                            else -> key
                        }
                        val start = target.selectionStart.coerceAtLeast(0)
                        val end = target.selectionEnd.coerceAtLeast(start)
                        target.text.replace(start, end, insert)
                        target.requestFocus()
                        target.setSelection((start + insert.length).coerceAtMost(target.text.length))
                    }
                }
            }
            keys.addView(button, LinearLayout.LayoutParams(-2, dp(36)).apply {
                marginEnd = dp(6)
            })
        }
        scroll.addView(keys)
        return scroll
    }

    private fun rounded(color: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
}

private class GraphView(context: android.content.Context) : View(context) {
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE8ECF2.toInt(); strokeWidth = dp(1).toFloat() }
    private val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF667085.toInt(); strokeWidth = dp(1.4f).toFloat() }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF7B8798.toInt()
        textSize = dp(10).toFloat()
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val expressions = mutableListOf<GraphExpression>()
    private var scale = dp(52).toFloat()
    private var offsetX = 0f
    private var offsetY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var scaling = false
    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
            scaling = true
            return true
        }
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            val oldScale = scale
            scale = (scale * detector.scaleFactor).coerceIn(dp(16).toFloat(), dp(240).toFloat())
            val cx = width / 2f + offsetX
            val cy = height / 2f + offsetY
            offsetX = detector.focusX - width / 2f - (detector.focusX - cx) * (scale / oldScale)
            offsetY = detector.focusY - height / 2f - (detector.focusY - cy) * (scale / oldScale)
            invalidate()
            return true
        }
        override fun onScaleEnd(detector: ScaleGestureDetector) {
            scaling = false
        }
    })

    fun setExpressions(items: List<GraphExpression>) {
        expressions.clear()
        expressions.addAll(items)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(0xFFFFFFFF.toInt())
        val cx = width / 2f + offsetX
        val cy = height / 2f + offsetY
        val unit = when {
            scale >= dp(85) -> 1
            scale >= dp(42) -> 2
            scale >= dp(22) -> 5
            else -> 10
        }
        val spacing = scale * unit
        var gx = cx % spacing
        if (gx < 0) gx += spacing
        while (gx <= width) {
            canvas.drawLine(gx, 0f, gx, height.toFloat(), gridPaint)
            gx += spacing
        }
        var gy = cy % spacing
        if (gy < 0) gy += spacing
        while (gy <= height) {
            canvas.drawLine(0f, gy, width.toFloat(), gy, gridPaint)
            gy += spacing
        }

        canvas.drawLine(0f, cy, width.toFloat(), cy, axisPaint)
        canvas.drawLine(cx, 0f, cx, height.toFloat(), axisPaint)

        val labelOffset = dp(5).toFloat()
        val xStart = floor((0f - cx) / spacing).toInt()
        val xEnd = ceil((width - cx) / spacing).toInt()
        for (i in xStart..xEnd) {
            val px = cx + i * spacing
            if (px in 0f..width.toFloat() && i != 0) {
                canvas.drawText((i * unit).toString(), px + labelOffset, (cy + dp(14)).coerceIn(dp(14).toFloat(), height - dp(4).toFloat()), labelPaint)
            }
        }
        val yStart = floor((0f - cy) / spacing).toInt()
        val yEnd = ceil((height - cy) / spacing).toInt()
        for (i in yStart..yEnd) {
            val py = cy + i * spacing
            if (py in 0f..height.toFloat() && i != 0) {
                val label = (-i * unit).toString()
                canvas.drawText(label, (cx + labelOffset).coerceIn(dp(3).toFloat(), width - dp(28).toFloat()), py - labelOffset, labelPaint)
            }
        }
        if (cx in 0f..width.toFloat() && cy in 0f..height.toFloat()) {
            canvas.drawText("0", cx + labelOffset, cy + dp(14), labelPaint)
        }

        expressions.forEach { expression ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = expression.color
                strokeWidth = dp(2.6f).toFloat()
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val path = Path()
            var started = false
            for (px in 0..width step 2) {
                val mathX = ((px - cx) / scale).toDouble()
                val value = runCatching { ExpressionParser(expression.text, mathX).parse() }.getOrNull()
                if (value == null || !value.isFinite() || abs(value) > 1e4) {
                    started = false
                    continue
                }
                val py = cy - value.toFloat() * scale
                if (!py.isFinite() || py < -height * 20f || py > height * 21f) {
                    started = false
                    continue
                }
                if (!started) {
                    path.moveTo(px.toFloat(), py)
                    started = true
                } else {
                    path.lineTo(px.toFloat(), py)
                }
            }
            canvas.drawPath(path, paint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                lastY = event.y
                return true
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                scaling = true
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount == 1 && !scaleDetector.isInProgress && !scaling) {
                    offsetX += event.x - lastX
                    offsetY += event.y - lastY
                    invalidate()
                }
                lastX = event.x
                lastY = event.y
                return true
            }
            MotionEvent.ACTION_POINTER_UP -> {
                lastX = event.getX(0)
                lastY = event.getY(0)
                scaling = false
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                scaling = false
                return true
            }
        }
        return true
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).roundToInt()
}

private class ExpressionParser(private val source: String, private val x: Double) {
    private val tokens = tokenize(source)
    private var position = 0

    fun parse(): Double {
        require(tokens.isNotEmpty()) { "Пустое выражение" }
        val result = expression()
        require(position == tokens.size) { "Неожиданный символ" }
        return result
    }

    private fun expression(): Double {
        var value = term()
        while (peek("+") || peek("-")) {
            val op = next()
            val rhs = term()
            value = if (op == "+") value + rhs else value - rhs
        }
        return value
    }

    private fun term(): Double {
        var value = power()
        while (peek("*") || peek("/")) {
            val op = next()
            val rhs = power()
            value = if (op == "*") value * rhs else value / rhs
        }
        return value
    }

    private fun power(): Double {
        val base = unary()
        return if (peek("^")) {
            next()
            base.pow(power())
        } else base
    }

    private fun unary(): Double {
        if (peek("+")) { next(); return unary() }
        if (peek("-")) { next(); return -unary() }
        return atom()
    }

    private fun atom(): Double {
        val token = next()
        token.toDoubleOrNull()?.let { return it }
        if (token == "x") return x
        if (token == "pi") return Math.PI
        if (token == "e") return Math.E
        if (peek("(")) {
            next()
            val arg = expression()
            require(next() == ")") { "Ожидалась )" }
            return when (token.lowercase()) {
                "sin" -> sin(arg)
                "cos" -> cos(arg)
                "tan" -> tan(arg)
                "sqrt" -> sqrt(arg)
                "abs" -> abs(arg)
                "ln" -> ln(arg)
                "log" -> log10(arg)
                "exp" -> exp(arg)
                else -> error("Неизвестная функция: $token")
            }
        }
        error("Неизвестное значение: $token")
    }

    private fun peek(value: String) = tokens.getOrNull(position) == value
    private fun next() = tokens.getOrNull(position++) ?: error("Неожиданный конец выражения")

    private fun tokenize(input: String): List<String> {
        val tokenPattern = Regex("[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+|[a-zA-Z]+|[+\\-*/^()]")
        val result = mutableListOf<String>()
        var index = 0
        while (index < input.length) {
            if (input[index].isWhitespace()) {
                index++
                continue
            }
            val match = tokenPattern.find(input, index)
            require(match != null && match.range.first == index) { "Недопустимый символ" }
            result.add(match.value)
            index = match.range.last + 1
        }
        return result
    }
}
