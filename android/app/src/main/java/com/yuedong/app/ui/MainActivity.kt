package com.yuedong.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.yuedong.app.R
import com.yuedong.app.YuedongApp
import com.yuedong.app.ui.history.HistoryFragment
import com.yuedong.app.ui.home.HomeFragment
import com.yuedong.app.ui.profile.ProfileFragment
import com.yuedong.app.ui.stats.StatsFragment
import com.yuedong.app.workout.WorkoutService

class MainActivity : AppCompatActivity(), SensorEventListener {
    private lateinit var sensorManager: SensorManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        findViewById<TextView>(R.id.tabHome).setOnClickListener { show(HomeFragment(), R.id.tabHome) }
        findViewById<TextView>(R.id.tabHistory).setOnClickListener { show(HistoryFragment(), R.id.tabHistory) }
        findViewById<TextView>(R.id.tabStats).setOnClickListener { show(StatsFragment(), R.id.tabStats) }
        findViewById<TextView>(R.id.tabMe).setOnClickListener { show(ProfileFragment(), R.id.tabMe) }
        findViewById<android.view.View>(R.id.tabSport).setOnClickListener {
            startActivity(Intent(this, StartWorkoutActivity::class.java))
        }
        if (savedInstanceState == null) show(HomeFragment(), R.id.tabHome)
        requestBasicPermissions()
        maybeRestoreWorkout()
        Thread { YuedongApp.instance.repo.syncNow() }.start()
    }

    override fun onResume() {
        super.onResume()
        sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
        (supportFragmentManager.findFragmentById(R.id.container) as? Refreshable)?.refresh()
    }

    override fun onPause() {
        sensorManager.unregisterListener(this)
        super.onPause()
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_STEP_COUNTER) return
        val prefs = YuedongApp.instance.repo.prefs
        val today = java.time.LocalDate.now().toString()
        val total = event.values[0].toLong()
        if (prefs.stepBaselineDay != today || prefs.stepBaseline < 0) {
            prefs.stepBaselineDay = today
            prefs.stepBaseline = total
        }
        prefs.todaySteps = (total - prefs.stepBaseline).toInt().coerceAtLeast(0)
        (supportFragmentManager.findFragmentById(R.id.container) as? Refreshable)?.refresh()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    fun openStart(sport: String? = null) {
        startActivity(Intent(this, StartWorkoutActivity::class.java).putExtra("sport", sport))
    }

    private fun show(fragment: Fragment, tabId: Int) {
        supportFragmentManager.beginTransaction().replace(R.id.container, fragment).commit()
        listOf(R.id.tabHome, R.id.tabHistory, R.id.tabStats, R.id.tabMe).forEach { id ->
            val tab = findViewById<TextView>(id)
            val on = id == tabId
            tab.setTextColor(ContextCompat.getColor(this, if (on) R.color.dark_green else R.color.muted))
            tab.paint.isFakeBoldText = on
        }
    }

    private fun requestBasicPermissions() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 29 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED
        ) {
            needed += Manifest.permission.ACTIVITY_RECOGNITION
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            needed += Manifest.permission.POST_NOTIFICATIONS
        }
        if (needed.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, needed.toTypedArray(), 11)
        }
    }

    private fun maybeRestoreWorkout() {
        val raw = YuedongApp.instance.repo.prefs.loadActive() ?: return
        if (raw.isBlank()) return
        AlertDialog.Builder(this)
            .setTitle("有未完成的运动")
            .setMessage("上次记录被中断。可以继续、结束并保存，或放弃这次记录。")
            .setPositiveButton("继续运动") { _, _ ->
                startService(Intent(this, WorkoutService::class.java).setAction(WorkoutService.ACTION_RESTORE))
                startActivity(Intent(this, LiveWorkoutActivity::class.java).putExtra("restored", true))
            }
            .setNeutralButton("结束并保存") { _, _ ->
                startService(Intent(this, WorkoutService::class.java).setAction(WorkoutService.ACTION_RESTORE))
                startActivity(Intent(this, LiveWorkoutActivity::class.java).putExtra("finishNow", true))
            }
            .setNegativeButton("放弃") { _, _ ->
                YuedongApp.instance.repo.prefs.saveActive(null)
            }
            .show()
    }
}

interface Refreshable {
    fun refresh()
}
