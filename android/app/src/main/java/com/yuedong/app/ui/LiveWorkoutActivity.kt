package com.yuedong.app.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.yuedong.app.R
import com.yuedong.app.YuedongApp
import com.yuedong.app.ui.widget.RouteMapView
import com.yuedong.app.workout.Sport
import com.yuedong.app.workout.WorkoutService

class LiveWorkoutActivity : AppCompatActivity() {
    private var service: WorkoutService? = null
    private var bound = false
    private val handler = Handler(Looper.getMainLooper())
    private var finishDownAt = 0L
    private var unlockDownAt = 0L

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            service = (binder as WorkoutService.LocalBinder).service()
            bound = true
            service?.listener = { runOnUiThread { render() } }
            if (intent.getBooleanExtra("finishNow", false)) {
                finishWorkout(force = true)
            } else {
                render()
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            bound = false
            service = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTheme(R.style.Theme_Yuedong_Dark)
        setContentView(R.layout.activity_live)
        findViewById<RouteMapView>(R.id.liveMap).emptyText = "室内运动，无轨迹"
        findViewById<TextView>(R.id.btnPause).setOnClickListener {
            if (service?.engine?.locked == true) return@setOnClickListener
            service?.pause()
            render()
        }
        findViewById<TextView>(R.id.btnResume).setOnClickListener {
            service?.resume()
            render()
        }
        findViewById<TextView>(R.id.btnLock).setOnClickListener {
            service?.engine?.locked = true
            render()
        }
        findViewById<TextView>(R.id.btnMap).setOnClickListener {
            Toast.makeText(this, "当前显示实时轨迹示意", Toast.LENGTH_SHORT).show()
        }
        bindLongPress(findViewById(R.id.btnFinish), 1500) { finishWorkout(false) }
        bindLongPress(findViewById(R.id.btnUnlock), 800) {
            service?.engine?.locked = false
            render()
        }

        val restored = intent.getBooleanExtra("restored", false) || intent.getBooleanExtra("finishNow", false)
        if (!restored && intent.getBooleanExtra("countdown", true)) {
            showCountdown { beginWorkout() }
        } else if (!restored) {
            beginWorkout()
        } else {
            startService(Intent(this, WorkoutService::class.java).setAction(WorkoutService.ACTION_RESTORE))
        }
        bindService(Intent(this, WorkoutService::class.java), connection, Context.BIND_AUTO_CREATE)
    }

    override fun onDestroy() {
        service?.listener = null
        if (bound) unbindService(connection)
        super.onDestroy()
    }

    private fun beginWorkout() {
        val start = WorkoutService.startIntent(
            this,
            intent.getStringExtra("sport") ?: "outdoor_run",
            intent.getBooleanExtra("sim", false),
            intent.getStringExtra("goalType") ?: "free",
            intent.getDoubleExtra("goalValue", 0.0),
            intent.getBooleanExtra("voice", true),
            intent.getBooleanExtra("autoPause", true)
        )
        startForegroundService(start)
    }

    private fun showCountdown(onDone: () -> Unit) {
        val tv = findViewById<TextView>(R.id.tvCountdown)
        tv.visibility = View.VISIBLE
        var left = 3
        val tick = object : Runnable {
            override fun run() {
                if (left <= 0) {
                    tv.visibility = View.GONE
                    onDone()
                } else {
                    tv.text = left.toString()
                    left--
                    handler.postDelayed(this, 1000)
                }
            }
        }
        handler.post(tick)
    }

    private fun render() {
        val engine = service?.engine ?: return
        val state = engine.active ?: return
        val sport = Sport.from(state.sportType)
        findViewById<View>(R.id.panelRunning).visibility = if (state.paused) View.GONE else View.VISIBLE
        findViewById<View>(R.id.panelPaused).visibility = if (state.paused) View.VISIBLE else View.GONE
        findViewById<View>(R.id.panelLock).visibility = if (engine.locked) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.tvLiveStatus).text = "${sport.label} · 记录中"
        findViewById<TextView>(R.id.tvLiveGps).text = engine.gpsStatus
        findViewById<TextView>(R.id.tvSimBanner).visibility = if (state.simulated) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.tvDuration).text = Format.duration(state.durationSec)
        findViewById<TextView>(R.id.tvDistance).text = Format.km(state.distanceM)
        findViewById<TextView>(R.id.tvPaceLabel).text = if (sport.usesPace) "实时配速" else "实时速度"
        findViewById<TextView>(R.id.tvPace).text = if (sport.usesPace) Format.pace(engine.currentPaceSec) else Format.speed(engine.currentSpeedKmh)
        findViewById<TextView>(R.id.tvHeart).text = "心率\n--"
        findViewById<TextView>(R.id.tvKcal).text = "消耗\n${state.calories}"
        val cadence = if (state.durationSec > 0 && state.steps > 0) state.steps * 60 / state.durationSec else null
        findViewById<TextView>(R.id.tvCadence).text = "步频\n${cadence ?: "--"}"
        val map = findViewById<RouteMapView>(R.id.liveMap)
        map.emptyText = if (sport.outdoor || state.simulated) "等待定位…" else "室内运动，无轨迹"
        map.setPoints(state.points)

        findViewById<TextView>(R.id.tvPausedStatus).text = "${sport.label} · 已暂停"
        findViewById<TextView>(R.id.tvPausedDuration).text = Format.duration(state.durationSec)
        findViewById<TextView>(R.id.tvPausedMeta).text = "运动时长 · 暂停 ${Format.duration(state.pauseSec)}"
        findViewById<TextView>(R.id.tvPauseDistance).text = "距离          ${Format.km(state.distanceM)} 公里"
        val avgPace = if (state.distanceM > 20) (state.durationSec / (state.distanceM / 1000.0)).toInt() else null
        val avgSpeed = if (state.durationSec > 0) (state.distanceM / 1000.0) / (state.durationSec / 3600.0) else null
        findViewById<TextView>(R.id.tvPausePace).text =
            if (sport.usesPace) "平均配速      ${Format.pace(avgPace)} /公里" else "平均速度      ${Format.speed(avgSpeed)} 公里/时"
        findViewById<TextView>(R.id.tvPauseKcal).text = "消耗          ${state.calories} 千卡"
        findViewById<TextView>(R.id.tvPauseClimb).text = "累计爬升      ${state.elevationGainM.toInt()} 米"
    }

    private fun finishWorkout(force: Boolean) {
        val engine = service?.engine ?: return
        val state = engine.active ?: return
        if (!force && (state.distanceM < 100 || state.durationSec < 60)) {
            AlertDialog.Builder(this)
                .setTitle("本次运动距离过短")
                .setMessage("距离小于 100 米或时长小于 1 分钟，是否仍要保存？")
                .setPositiveButton("保存") { _, _ -> saveAndOpen() }
                .setNegativeButton("放弃") { _, _ ->
                    service?.discard()
                    finish()
                }
                .show()
            return
        }
        saveAndOpen()
    }

    private fun saveAndOpen() {
        val workout = service?.finishWorkout() ?: return
        YuedongApp.instance.repo.saveWorkout(workout)
        Thread { YuedongApp.instance.repo.syncNow() }.start()
        startActivity(Intent(this, SummaryActivity::class.java).putExtra("id", workout.clientId))
        finish()
    }

    private fun bindLongPress(view: View, holdMs: Long, action: () -> Unit) {
        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    if (view.id == R.id.btnFinish) finishDownAt = System.currentTimeMillis()
                    if (view.id == R.id.btnUnlock) unlockDownAt = System.currentTimeMillis()
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val start = if (view.id == R.id.btnFinish) finishDownAt else unlockDownAt
                    if (System.currentTimeMillis() - start >= holdMs) action()
                    else if (view.id == R.id.btnFinish) Toast.makeText(this, "请长按结束", Toast.LENGTH_SHORT).show()
                    true
                }
                else -> true
            }
        }
    }
}
