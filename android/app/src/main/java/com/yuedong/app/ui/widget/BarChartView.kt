package com.yuedong.app.ui.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.max

class BarChartView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {
    data class Bar(val label: String, val value: Double, val highlight: Boolean = false)

    private var bars: List<Bar> = emptyList()
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF6A756E.toInt()
        textSize = 28f
        textAlign = Paint.Align.CENTER
    }
    private val valueText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF16382B.toInt()
        textSize = 24f
        textAlign = Paint.Align.CENTER
    }

    fun setBars(value: List<Bar>) {
        bars = value
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (bars.isEmpty()) return
        val maxValue = max(bars.maxOf { it.value }, 0.1)
        val slot = width / bars.size.toFloat()
        val chartBottom = height - 40f
        val chartTop = 36f
        bars.forEachIndexed { index, bar ->
            val cx = slot * index + slot / 2f
            val h = ((chartBottom - chartTop) * (bar.value / maxValue)).toFloat()
            barPaint.color = if (bar.highlight) 0xFFC6F24E.toInt() else 0xFF1E4A38.toInt()
            if (bar.value <= 0.0) barPaint.color = 0xFFD9E0D6.toInt()
            val barW = slot * 0.38f
            canvas.drawRoundRect(cx - barW / 2, chartBottom - max(h, 8f), cx + barW / 2, chartBottom, 12f, 12f, barPaint)
            canvas.drawText(bar.label, cx, height - 8f, text)
            if (bar.value > 0) {
                canvas.drawText(String.format("%.1f", bar.value), cx, chartBottom - max(h, 8f) - 8f, valueText)
            }
        }
    }
}
