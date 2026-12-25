package com.yuedong.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.yuedong.app.R
import com.yuedong.app.YuedongApp
import com.yuedong.app.ui.widget.RingProgressView
import com.yuedong.app.workout.ReminderScheduler
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

class GoalsActivity : AppCompatActivity() {
    private val selectedDays = mutableSetOf<Int>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_goals)
        val repo = YuedongApp.instance.repo
        val goals = repo.goals()
        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<EditText>(R.id.etDailySteps).setText(goals.dailySteps.toString())
        findViewById<EditText>(R.id.etWeekDistance).setText(goals.weeklyDistanceKm.toString())
        findViewById<EditText>(R.id.etWeekCount).setText(goals.weeklyCount.toString())
        findViewById<Switch>(R.id.switchReminder).isChecked = goals.reminderEnabled
        findViewById<EditText>(R.id.etReminderTime).setText(goals.reminderTime)
        findViewById<Switch>(R.id.switchSedentary).isChecked = goals.sedentaryEnabled
        findViewById<Switch>(R.id.switchGoalNotify).isChecked = goals.goalNotifyEnabled
        selectedDays += goals.reminderDays.split(",").mapNotNull { it.toIntOrNull() }
        renderDays()
        val steps = repo.prefs.todaySteps
        val pct = if (goals.dailySteps == 0) 0 else (steps * 100 / goals.dailySteps).coerceAtMost(100)
        findViewById<TextView>(R.id.tvTodaySteps).text = "今日已走 $steps 步"
        val ring = findViewById<RingProgressView>(R.id.goalRing)
        ring.progress = pct / 100f
        ring.centerText = "$pct%"
        val weekStart = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()
        val week = repo.workouts().filter { it.startedAt.take(10) >= weekStart }
        val weekKm = week.sumOf { it.distanceM } / 1000.0
        findViewById<TextView>(R.id.tvWeekDistance).text =
            "本周已完成 ${"%.2f".format(weekKm)} 公里，还差 ${"%.2f".format((goals.weeklyDistanceKm - weekKm).coerceAtLeast(0.0))} 公里"
        findViewById<TextView>(R.id.tvWeekCount).text = "本周已运动 ${week.size} 次 · 目标 ${goals.weeklyCount} 次"
        findViewById<TextView>(R.id.btnSave).setOnClickListener { save() }
    }

    private fun renderDays() {
        val row = findViewById<LinearLayout>(R.id.dayRow)
        row.removeAllViews()
        listOf("一", "二", "三", "四", "五", "六", "日").forEachIndexed { index, label ->
            val day = index + 1
            val chip = TextView(this).apply {
                text = label
                gravity = Gravity.CENTER
                val on = day in selectedDays
                setBackgroundResource(if (on) R.drawable.bg_chip_on else R.drawable.bg_chip)
                setTextColor(ContextCompat.getColor(this@GoalsActivity, if (on) R.color.lime else R.color.text))
                setOnClickListener {
                    if (day in selectedDays) selectedDays.remove(day) else selectedDays.add(day)
                    renderDays()
                }
            }
            row.addView(chip, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply { marginEnd = 6 })
        }
    }

    private fun save() {
        val repo = YuedongApp.instance.repo
        val goals = repo.goals()
        goals.dailySteps = findViewById<EditText>(R.id.etDailySteps).text.toString().toIntOrNull() ?: 10000
        goals.weeklyDistanceKm = findViewById<EditText>(R.id.etWeekDistance).text.toString().toDoubleOrNull() ?: 30.0
        goals.weeklyCount = findViewById<EditText>(R.id.etWeekCount).text.toString().toIntOrNull() ?: 4
        goals.reminderEnabled = findViewById<Switch>(R.id.switchReminder).isChecked
        goals.reminderTime = findViewById<EditText>(R.id.etReminderTime).text.toString().ifBlank { "18:30" }
        goals.reminderDays = selectedDays.sorted().joinToString(",")
        goals.sedentaryEnabled = findViewById<Switch>(R.id.switchSedentary).isChecked
        goals.goalNotifyEnabled = findViewById<Switch>(R.id.switchGoalNotify).isChecked
        repo.saveGoals(goals)
        if (goals.reminderEnabled && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 31)
        }
        ReminderScheduler.reschedule(this)
        Thread { repo.syncNow() }.start()
        Toast.makeText(this, "目标已保存", Toast.LENGTH_SHORT).show()
        finish()
    }
}
