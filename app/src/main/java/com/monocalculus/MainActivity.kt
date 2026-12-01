package com.monocalculus

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.*

class MainActivity : Activity() {
    private lateinit var graph: GraphView
    private lateinit var expression: EditText
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.BLACK
        window.navigationBarColor = android.graphics.Color.BLACK
        window.decorView.systemUiVisibility = 0

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 12)
            setBackgroundColor(android.graphics.Color.rgb(12, 12, 12))
        }
        val heading = TextView(this).apply {
            text = "MONO CALCULUS"
            textSize = 20f
            setTextColor(android.graphics.Color.WHITE)
            letterSpacing = 0.12f
        }
        val subtitle = TextView(this).apply {
            text = "GRAPHING WORKSPACE  ·  OFFLINE"
            textSize = 10f
            setTextColor(android.graphics.Color.LTGRAY)
            setPadding(0, 4, 0, 14)
        }
        expression = EditText(this).apply {
            setText("sin(x)")
            setSingleLine(true)
            textSize = 17f
            setTextColor(android.graphics.Color.WHITE)
            setHintTextColor(android.graphics.Color.GRAY)
            setHint("Например: x^2 или sin(x)")
            setBackgroundColor(android.graphics.Color.rgb(35, 35, 35))
            setPadding(14, 8, 14, 8)
        }
        val plot = Button(this).apply {
            text = "ПОСТРОИТЬ ГРАФИК"
            setTextColor(android.graphics.Color.BLACK)
            setBackgroundColor(android.graphics.Color.WHITE)
            setOnClickListener { graph.setExpression(expression.text.toString()) }
        }
        status = TextView(this).apply {
            text = "y = sin(x)     ·     Масштаб: 1×"
            textSize = 12f
            setTextColor(android.graphics.Color.LTGRAY)
            setPadding(2, 8, 2, 8)
        }
        graph = GraphView(this)
        root.addView(heading)
        root.addView(subtitle)
        root.addView(expression)
        root.addView(plot)
        root.addView(status)
        root.addView(graph, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }
}

private class GraphView(context: android.content.Context) : View(context) {
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF303030.toInt(); strokeWidth = 1f }
    private val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFAAAAAA.toInt(); strokeWidth = 1.5f }
    private val curvePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; strokeWidth = 3f; style = Paint.Style.STROKE }
    private var expression = "sin(x)"
    private var scale = 55f
    private var offsetX = 0f
    private var offsetY = 0f

    fun setExpression(value: String) { expression = value; invalidate() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(0xFF080808.toInt())
        val cx = width / 2f + offsetX
        val cy = height / 2f + offsetY
        var x = cx % scale
        while (x < width) { canvas.drawLine(x, 0f, x, height.toFloat(), gridPaint); x += scale }
        x = cx % scale
        while (x > 0) { canvas.drawLine(x, 0f, x, height.toFloat(), gridPaint); x -= scale }
        var y = cy % scale
        while (y < height) { canvas.drawLine(0f, y, width.toFloat(), y, gridPaint); y += scale }
        y = cy % scale
        while (y > 0) { canvas.drawLine(0f, y, width.toFloat(), y, gridPaint); y -= scale }
        canvas.drawLine(0f, cy, width.toFloat(), cy, axisPaint)
        canvas.drawLine(cx, 0f, cx, height.toFloat(), axisPaint)

        val path = Path()
        var started = false
        for (px in 0..width step 2) {
            val mathX = ((px - cx) / scale).toDouble()
            val value = runCatching { ExpressionParser(expression, mathX).parse() }.getOrNull()
            if (value == null || !value.isFinite() || abs(value) > 1e4) { started = false; continue }
            val py = cy - value.toFloat() * scale
            if (!started) { path.moveTo(px.toFloat(), py); started = true } else path.lineTo(px.toFloat(), py)
        }
        canvas.drawPath(path, curvePaint)
    }

    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        when (event.action) {
            android.view.MotionEvent.ACTION_DOWN -> { lastX = event.x; lastY = event.y; return true }
            android.view.MotionEvent.ACTION_MOVE -> { offsetX += event.x - lastX; offsetY += event.y - lastY; lastX = event.x; lastY = event.y; invalidate(); return true }
            android.view.MotionEvent.ACTION_UP -> return true
        }
        return true
    }
    private var lastX = 0f
    private var lastY = 0f
}

private class ExpressionParser(private val source: String, private val x: Double) {
    private val tokens = Regex("\\s*([0-9]*\\.?[0-9]+|[a-zA-Z]+|\\+|\\-|\\*|/|\\^|\\(|\\))")
        .findAll(source).map { it.groupValues[1] }.toList()
    private var position = 0

    fun parse(): Double {
        require(tokens.isNotEmpty()) { "Пустое выражение" }
        val result = expression()
        require(position == tokens.size) { "Неожиданный символ" }
        return result
    }
    private fun expression(): Double {
        var value = term()
        while (peek("+") || peek("-")) { val op = next(); val rhs = term(); value = if (op == "+") value + rhs else value - rhs }
        return value
    }
    private fun term(): Double {
        var value = power()
        while (peek("*") || peek("/")) { val op = next(); val rhs = power(); value = if (op == "*") value * rhs else value / rhs }
        return value
    }
    private fun power(): Double {
        val base = unary()
        return if (peek("^")) { next(); base.pow(power()) } else base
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
            next(); val arg = expression(); require(next() == ")") { "Ожидалась )" }
            return when (token.lowercase()) {
                "sin" -> sin(arg); "cos" -> cos(arg); "tan" -> tan(arg)
                "sqrt" -> sqrt(arg); "abs" -> abs(arg); "ln" -> ln(arg)
                "log" -> log10(arg); "exp" -> exp(arg)
                else -> error("Неизвестная функция: $token")
            }
        }
        error("Неизвестное значение: $token")
    }
    private fun peek(value: String) = tokens.getOrNull(position) == value
    private fun next() = tokens.getOrNull(position++) ?: error("Неожиданный конец выражения")
}
