package com.yuedong.app.ui.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

class DonutChartView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {
    data class Slice(val value: Double, val color: Int)

    private var slices: List<Slice> = emptyList()
    var centerText: String = "0"
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 28f
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF16382B.toInt()
        textAlign = Paint.Align.CENTER
        textSize = 36f
        isFakeBoldText = true
    }

    fun setSlices(value: List<Slice>) {
        slices = value
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = 24f
        val rect = RectF(pad, pad, width - pad, height - pad)
        val total = slices.sumOf { it.value }
        if (total <= 0) {
            paint.color = 0xFFD9E0D6.toInt()
            canvas.drawArc(rect, 0f, 360f, false, paint)
        } else {
            var start = -90f
            slices.forEach { slice ->
                val sweep = (slice.value / total * 360.0).toFloat()
                paint.color = slice.color
                canvas.drawArc(rect, start, sweep, false, paint)
                start += sweep
            }
        }
        canvas.drawText(centerText, width / 2f, height / 2f + 12f, text)
    }
}
