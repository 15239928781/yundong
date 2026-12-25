package com.yuedong.app.ui.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View

class LineChartView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {
    private var values: List<Float> = emptyList()
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFF6B5A.toInt()
        strokeWidth = 5f
        style = Paint.Style.STROKE
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x33FF6B5A
        style = Paint.Style.FILL
    }
    private val hint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF6A756E.toInt()
        textSize = 32f
        textAlign = Paint.Align.CENTER
    }

    fun setValues(value: List<Float>) {
        values = value
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (values.size < 2) {
            canvas.drawText("暂无心率数据", width / 2f, height / 2f, hint)
            return
        }
        val min = values.minOrNull() ?: 0f
        val max = (values.maxOrNull() ?: 1f).coerceAtLeast(min + 1f)
        val path = Path()
        val fillPath = Path()
        values.forEachIndexed { index, v ->
            val x = index / (values.size - 1f) * width
            val y = height - ((v - min) / (max - min) * (height - 16f)) - 8f
            if (index == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, height.toFloat())
                fillPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(width.toFloat(), height.toFloat())
        fillPath.close()
        canvas.drawPath(fillPath, fill)
        canvas.drawPath(path, line)
    }
}
