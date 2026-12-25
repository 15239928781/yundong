package com.yuedong.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.yuedong.app.R
import com.yuedong.app.YuedongApp
import com.yuedong.app.ui.widget.RouteMapView
import com.yuedong.app.workout.Sport

class StartWorkoutActivity : AppCompatActivity() {
    private var sport = Sport.OUTDOOR_RUN
    private var goalType = "free"
    private var goalValue = 5.0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_start)
        val prefs = YuedongApp.instance.repo.prefs
        sport = Sport.from(intent.getStringExtra("sport") ?: prefs.lastSport)
        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<TextView>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<Switch>(R.id.switchVoice).isChecked = prefs.voiceEnabled
        findViewById<Switch>(R.id.switchAutoPause).isChecked = prefs.autoPause
        findViewById<Switch>(R.id.switchSim).isChecked = prefs.simulationDefault
        findViewById<RouteMapView>(R.id.mapPreview).emptyText = "示意地图 · 开始后记录轨迹"
        findViewById<TextView>(R.id.btnMinus).setOnClickListener { adjustGoal(-1) }
        findViewById<TextView>(R.id.btnPlus).setOnClickListener { adjustGoal(1) }
        findViewById<TextView>(R.id.btnStart).setOnClickListener { tryStart() }
        renderSports()
        renderGoals()
        refreshGps()
    }

    override fun onResume() {
        super.onResume()
        refreshGps()
    }

    private fun renderSports() {
        val row = findViewById<LinearLayout>(R.id.sportRow)
        row.removeAllViews()
        Sport.entries.forEach { item ->
            val chip = TextView(this).apply {
                text = item.label
                gravity = Gravity.CENTER
                setPadding(28, 20, 28, 20)
                val on = item == sport
                setBackgroundResource(if (on) R.drawable.bg_chip_on else R.drawable.bg_chip)
                setTextColor(ContextCompat.getColor(this@StartWorkoutActivity, if (on) R.color.lime else R.color.text))
                setOnClickListener {
                    sport = item
                    renderSports()
                    findViewById<TextView>(R.id.btnStart).text = "开始${item.label}"
                    refreshGps()
                }
            }
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.marginEnd = 12
            row.addView(chip, lp)
        }
        findViewById<TextView>(R.id.btnStart).text = "开始${sport.label}"
    }

    private fun renderGoals() {
        val row = findViewById<LinearLayout>(R.id.goalRow)
        row.removeAllViews()
        listOf("free" to "自由运动", "distance" to "距离", "duration" to "时长", "calorie" to "消耗").forEach { (id, label) ->
            val chip = TextView(this).apply {
                text = label
                gravity = Gravity.CENTER
                val on = goalType == id
                setBackgroundResource(if (on) R.drawable.bg_chip_on else R.drawable.bg_chip)
                setTextColor(ContextCompat.getColor(this@StartWorkoutActivity, if (on) R.color.lime else R.color.text))
                setOnClickListener {
                    goalType = id
                    goalValue = when (id) {
                        "distance" -> 5.0
                        "duration" -> 30.0
                        "calorie" -> 300.0
                        else -> 0.0
                    }
                    renderGoals()
                }
            }
            row.addView(chip, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply { marginEnd = 8 })
        }
        val valueView = findViewById<TextView>(R.id.tvGoalValue)
        valueView.text = when (goalType) {
            "distance" -> String.format("%.2f 公里", goalValue)
            "duration" -> "${goalValue.toInt()} 分钟"
            "calorie" -> "${goalValue.toInt()} 千卡"
            else -> "自由运动"
        }
    }

    private fun adjustGoal(direction: Int) {
        if (goalType == "free") return
        goalValue = when (goalType) {
            "distance" -> (goalValue + direction * 0.5).coerceIn(0.5, 50.0)
            "duration" -> (goalValue + direction * 5).coerceIn(5.0, 300.0)
            else -> (goalValue + direction * 50).coerceIn(50.0, 2000.0)
        }
        renderGoals()
    }

    private fun refreshGps() {
        val tv = findViewById<TextView>(R.id.tvGps)
        val sim = findViewById<Switch>(R.id.switchSim).isChecked
        if (sim) {
            tv.text = "模拟定位（调试）"
            return
        }
        if (!sport.outdoor) {
            tv.text = "室内模式 · 不依赖 GPS"
            return
        }
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            tv.text = "尚未授权定位"
            return
        }
        val lm = getSystemService(LOCATION_SERVICE) as LocationManager
        if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            tv.text = "请开启系统定位"
            return
        }
        tv.text = "GPS 搜索中"
        try {
            val last = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (last != null) {
                tv.text = when {
                    last.accuracy <= 12f -> "GPS 信号良好"
                    last.accuracy <= 30f -> "GPS 信号一般"
                    else -> "GPS 信号较弱"
                }
            }
        } catch (_: SecurityException) {
            tv.text = "尚未授权定位"
        }
    }

    private fun tryStart() {
        val prefs = YuedongApp.instance.repo.prefs
        prefs.voiceEnabled = findViewById<Switch>(R.id.switchVoice).isChecked
        prefs.autoPause = findViewById<Switch>(R.id.switchAutoPause).isChecked
        prefs.lastSport = sport.id
        val simulated = findViewById<Switch>(R.id.switchSim).isChecked
        if (sport.outdoor && !simulated) {
            val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                AlertDialog.Builder(this)
                    .setTitle("需要定位权限")
                    .setMessage("户外运动要用定位记录距离和轨迹。拒绝后仍可改用室内跑步。")
                    .setPositiveButton("授权定位") { _, _ ->
                        ActivityCompat.requestPermissions(
                            this,
                            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                            21
                        )
                    }
                    .setNeutralButton("改为室内跑步") { _, _ ->
                        sport = Sport.INDOOR_RUN
                        renderSports()
                        refreshGps()
                    }
                    .setNegativeButton("取消", null)
                    .show()
                return
            }
            val lm = getSystemService(LOCATION_SERVICE) as LocationManager
            if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER) && !lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                AlertDialog.Builder(this)
                    .setTitle("系统定位已关闭")
                    .setMessage("请开启系统定位服务，或改为室内跑步。")
                    .setPositiveButton("前往设置") { _, _ ->
                        startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    }
                    .setNeutralButton("改为室内跑步") { _, _ ->
                        sport = Sport.INDOOR_RUN
                        renderSports()
                    }
                    .setNegativeButton("取消", null)
                    .show()
                return
            }
        }
        val intent = Intent(this, LiveWorkoutActivity::class.java)
            .putExtra("sport", sport.id)
            .putExtra("sim", simulated)
            .putExtra("goalType", goalType)
            .putExtra("goalValue", goalValue)
            .putExtra("voice", prefs.voiceEnabled)
            .putExtra("autoPause", prefs.autoPause)
            .putExtra("countdown", prefs.countdownEnabled)
        startActivity(intent)
        finish()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 21) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
                tryStart()
            } else {
                AlertDialog.Builder(this)
                    .setTitle("定位权限被拒绝")
                    .setMessage("户外运动需要定位。你可以前往设置开启，或改用室内跑步。")
                    .setPositiveButton("前往设置") { _, _ ->
                        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                    }
                    .setNeutralButton("改为室内跑步") { _, _ ->
                        sport = Sport.INDOOR_RUN
                        renderSports()
                        refreshGps()
                    }
                    .setNegativeButton("取消", null)
                    .show()
            }
        }
    }
}
