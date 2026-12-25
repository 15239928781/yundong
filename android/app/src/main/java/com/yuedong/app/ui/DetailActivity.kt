package com.yuedong.app.ui

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.yuedong.app.R
import com.yuedong.app.YuedongApp
import com.yuedong.app.ui.widget.LineChartView
import com.yuedong.app.ui.widget.RouteMapView
import com.yuedong.app.workout.Sport

class DetailActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detail)
        val id = intent.getStringExtra("id").orEmpty()
        val workout = YuedongApp.instance.repo.workout(id)
        if (workout == null) {
            finish()
            return
        }
        val sport = Sport.from(workout.sportType)
        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<TextView>(R.id.tvDetailSport).text = sport.label + if (workout.sampleData) " · 示例数据" else ""
        findViewById<TextView>(R.id.tvDetailMeta).text = "${workout.startedAt} · ${workout.locationName ?: ""}"
        findViewById<TextView>(R.id.tvDetailDistance).text = Format.km(workout.distanceM) + " 公里"
        val map = findViewById<RouteMapView>(R.id.detailMap)
        map.emptyText = if (workout.points.isEmpty()) "室内运动，无轨迹" else "起点 / 终点"
        map.setPoints(workout.points)
        findViewById<TextView>(R.id.tvDetailStats).text = """
            运动时长  ${Format.duration(workout.durationSec)}    平均配速  ${if (sport.usesPace) Format.pace(workout.avgPaceSec) else Format.speed(workout.avgSpeedKmh)}
            消耗  ${workout.calories ?: 0} 千卡    平均心率  --
            平均步频  ${workout.avgCadence ?: "--"}    累计爬升  ${workout.elevationGainM?.toInt() ?: "--"} 米
        """.trimIndent()
        findViewById<LineChartView>(R.id.heartChart).setValues(emptyList())
        val note = listOfNotNull(workout.feeling, workout.note).joinToString(" · ").ifBlank { "还没有备注" }
        findViewById<TextView>(R.id.tvNote).text = "感受与备注\n$note"
        findViewById<TextView>(R.id.btnDelete).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("删除这条记录？")
                .setMessage("删除后，历史记录和统计会一起更新。")
                .setPositiveButton("删除") { _, _ ->
                    YuedongApp.instance.repo.deleteWorkout(id)
                    Thread { YuedongApp.instance.repo.syncNow() }.start()
                    finish()
                }
                .setNegativeButton("取消", null)
                .show()
        }
    }
}
