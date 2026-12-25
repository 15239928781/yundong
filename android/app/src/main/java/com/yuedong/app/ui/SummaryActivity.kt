package com.yuedong.app.ui

import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.yuedong.app.R
import com.yuedong.app.YuedongApp
import com.yuedong.app.ui.widget.RouteMapView
import com.yuedong.app.workout.Sport

class SummaryActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_summary)
        val workout = YuedongApp.instance.repo.workout(intent.getStringExtra("id").orEmpty())
        if (workout == null) {
            finish()
            return
        }
        val sport = Sport.from(workout.sportType)
        findViewById<TextView>(R.id.tvSummarySport).text = "${sport.label} · 已完成" +
            if (workout.simulated) " · 模拟定位" else if (workout.distanceEstimated) " · 距离为估算" else ""
        findViewById<TextView>(R.id.tvSummaryDistance).text = Format.km(workout.distanceM) + " 公里"
        findViewById<TextView>(R.id.tvSummaryMeta).text = "${workout.startedAt} · ${workout.locationName ?: ""}"
        val map = findViewById<RouteMapView>(R.id.summaryMap)
        map.emptyText = if (workout.points.isEmpty()) "室内运动，无轨迹" else "轨迹"
        map.setPoints(workout.points)
        findViewById<TextView>(R.id.tvSummaryStats).text = """
            运动时长  ${Format.duration(workout.durationSec)}      总时长  ${Format.duration(workout.totalSec)}
            平均配速  ${if (sport.usesPace) Format.pace(workout.avgPaceSec) else Format.speed(workout.avgSpeedKmh) + " 公里/时"}      平均心率  --
            消耗  ${workout.calories ?: 0} 千卡      步数  ${workout.steps ?: "--"}
            平均步频  ${workout.avgCadence ?: "--"}      累计爬升  ${workout.elevationGainM?.toInt() ?: "--"} 米
        """.trimIndent()
        val fastest = workout.splits.filter { (it.paceSec ?: Int.MAX_VALUE) > 0 }.minByOrNull { it.paceSec ?: Int.MAX_VALUE }
        findViewById<TextView>(R.id.tvSplits).text = if (workout.splits.isEmpty()) {
            "分段配速\n暂无分段"
        } else {
            "分段配速\n" + workout.splits.joinToString("\n") { split ->
                val mark = if (fastest != null && split.index == fastest.index) "  最快" else ""
                val label = if (split.distanceM >= 999) split.index.toString() else String.format("%.2f", split.distanceM / 1000.0)
                "$label    ${Format.pace(split.paceSec)}$mark"
            }
        }
        findViewById<TextView>(R.id.btnDone).setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
            finish()
        }
        findViewById<TextView>(R.id.btnShare).setOnClickListener {
            val text = "跃动 · ${sport.label} ${Format.km(workout.distanceM)} 公里，用时 ${Format.duration(workout.durationSec)}"
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "分享运动"))
        }
    }
}
