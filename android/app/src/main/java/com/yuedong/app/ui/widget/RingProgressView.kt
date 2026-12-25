package com.yuedong.app.ui.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

class RingProgressView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {
    var progress: Float = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }
    var centerText: String = ""
        set(value) {
            field = value
            invalidate()
        }
    var dark: Boolean = false

    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 16f
        strokeCap = Paint.Cap.ROUND
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 16f
        strokeCap = Paint.Cap.ROUND
        color = 0xFFC6F24E.toInt()
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 32f
        isFakeBoldText = true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = 18f
        val rect = RectF(pad, pad, width - pad, height - pad)
        track.color = if (dark) 0xFF2A3A32.toInt() else 0xFFE3E8DF.toInt()
        text.color = if (dark) 0xFFC6F24E.toInt() else 0xFF16382B.toInt()
        canvas.drawArc(rect, 0f, 360f, false, track)
        canvas.drawArc(rect, -90f, 360f * progress, false, arc)
        canvas.drawText(centerText, width / 2f, height / 2f + 12f, text)
    }
}
