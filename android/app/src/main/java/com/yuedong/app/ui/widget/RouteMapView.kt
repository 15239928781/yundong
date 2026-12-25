package com.yuedong.app.ui.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import com.yuedong.app.data.TrackPoint
import kotlin.math.max

class RouteMapView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE7F0E4.toInt() }
    private val road = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD5E0D2.toInt()
        strokeWidth = 10f
        style = Paint.Style.STROKE
    }
    private val water = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD3E6F2.toInt() }
    private val park = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD7EBC8.toInt() }
    private val route = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF7BCB2A.toInt()
        strokeWidth = 10f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val start = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF6B5A.toInt() }
    private val end = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFC6F24E.toInt() }
    private val endStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF16382B.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private var points: List<TrackPoint> = emptyList()
    var emptyText: String = "等待定位…"

    fun setPoints(value: List<TrackPoint>) {
        points = value
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bg)
        canvas.drawCircle(width * 0.72f, height * 0.28f, width * 0.22f, park)
        canvas.drawRoundRect(0f, height * 0.62f, width * 0.28f, height.toFloat(), 40f, 40f, water)
        canvas.drawLine(0f, height * 0.35f, width.toFloat(), height * 0.42f, road)
        canvas.drawLine(width * 0.3f, 0f, width * 0.38f, height.toFloat(), road)
        if (points.size < 2) {
            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF6A756E.toInt()
                textSize = 36f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(emptyText, width / 2f, height / 2f, text)
            return
        }
        val minLat = points.minOf { it.lat }
        val maxLat = points.maxOf { it.lat }
        val minLng = points.minOf { it.lng }
        val maxLng = points.maxOf { it.lng }
        val pad = 36f
        val spanLat = max(maxLat - minLat, 0.0003)
        val spanLng = max(maxLng - minLng, 0.0003)
        fun x(lng: Double) = pad + ((lng - minLng) / spanLng * (width - pad * 2)).toFloat()
        fun y(lat: Double) = pad + ((maxLat - lat) / spanLat * (height - pad * 2)).toFloat()
        val path = Path()
        points.forEachIndexed { index, p ->
            if (index == 0) path.moveTo(x(p.lng), y(p.lat)) else path.lineTo(x(p.lng), y(p.lat))
        }
        canvas.drawPath(path, route)
        val first = points.first()
        val last = points.last()
        canvas.drawCircle(x(first.lng), y(first.lat), 12f, start)
        canvas.drawCircle(x(last.lng), y(last.lat), 12f, end)
        canvas.drawCircle(x(last.lng), y(last.lat), 12f, endStroke)
    }
}
