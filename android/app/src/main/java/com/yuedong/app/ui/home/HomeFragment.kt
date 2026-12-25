package com.yuedong.app.ui.home

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.yuedong.app.R
import com.yuedong.app.YuedongApp
import com.yuedong.app.ui.DetailActivity
import com.yuedong.app.ui.Format
import com.yuedong.app.ui.LiveWorkoutActivity
import com.yuedong.app.ui.MainActivity
import com.yuedong.app.ui.Refreshable
import com.yuedong.app.ui.widget.BarChartView
import com.yuedong.app.ui.widget.RingProgressView
import com.yuedong.app.workout.Sport
import com.yuedong.app.workout.WorkoutService
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

class HomeFragment : Fragment(), Refreshable {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_home, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.findViewById<View>(R.id.quickRun).setOnClickListener { (activity as MainActivity).openStart("outdoor_run") }
        view.findViewById<View>(R.id.quickWalk).setOnClickListener { (activity as MainActivity).openStart("walk") }
        view.findViewById<View>(R.id.quickRide).setOnClickListener { (activity as MainActivity).openStart("ride") }
        view.findViewById<View>(R.id.cardWeek).setOnClickListener {
            (activity as? MainActivity)?.findViewById<View>(R.id.tabStats)?.performClick()
        }
        view.findViewById<View>(R.id.tvRecover).setOnClickListener {
            startActivity(Intent(requireContext(), WorkoutService::class.java).setAction(WorkoutService.ACTION_RESTORE))
            startActivity(Intent(requireContext(), LiveWorkoutActivity::class.java).putExtra("restored", true))
        }
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun refresh() {
        val view = view ?: return
        val repo = YuedongApp.instance.repo
        val profile = repo.profile()
        val goals = repo.goals()
        val today = LocalDate.now()
        view.findViewById<TextView>(R.id.tvDate).text = Format.todayLabel() + " · " + Format.greeting()
        view.findViewById<TextView>(R.id.tvHello).text = "${profile.nickname}，今天也动一动"
        view.findViewById<TextView>(R.id.tvAvatar).text = profile.nickname.take(1)
        val steps = repo.prefs.todaySteps
        view.findViewById<TextView>(R.id.tvSteps).text = "%,d".format(steps)
        val stepPct = if (goals.dailySteps == 0) 0 else (steps * 100 / goals.dailySteps).coerceAtMost(100)
        view.findViewById<TextView>(R.id.tvStepGoal).text = "目标 ${goals.dailySteps} 步 · 已完成 ${stepPct}%"
        val ring = view.findViewById<RingProgressView>(R.id.ringSteps)
        ring.dark = true
        ring.progress = stepPct / 100f
        ring.centerText = "${stepPct}%"

        val workouts = repo.workouts()
        val todayItems = workouts.filter { it.startedAt.startsWith(today.toString()) }
        val todayDistance = todayItems.sumOf { it.distanceM }
        val todayKcal = todayItems.sumOf { it.calories ?: 0 }
        val todayDuration = todayItems.sumOf { it.durationSec }
        view.findViewById<TextView>(R.id.tvTodayDistance).text = "${Format.km(todayDistance)} 公里"
        view.findViewById<TextView>(R.id.tvTodayKcal).text = "$todayKcal 千卡"
        view.findViewById<TextView>(R.id.tvTodayDuration).text = Format.durationLong(todayDuration)

        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        view.findViewById<TextView>(R.id.tvWeekRange).text =
            "${weekStart.monthValue}月${weekStart.dayOfMonth}日 – ${weekStart.plusDays(6).monthValue}月${weekStart.plusDays(6).dayOfMonth}日"
        val weekItems = workouts.filter {
            val day = it.startedAt.take(10)
            day >= weekStart.toString() && day <= weekStart.plusDays(6).toString()
        }
        val weekDistance = weekItems.sumOf { it.distanceM }
        val weekPct = ((weekDistance / 1000.0) / goals.weeklyDistanceKm * 100).toInt().coerceAtMost(999)
        view.findViewById<TextView>(R.id.tvWeekDistance).text = "${Format.km(weekDistance)} / ${goals.weeklyDistanceKm.toInt()} 公里"
        view.findViewById<TextView>(R.id.tvWeekGoal).text = "周目标 ${weekPct}%"
        val labels = listOf("一", "二", "三", "四", "五", "六", "日")
        val bars = (0..6).map { offset ->
            val day = weekStart.plusDays(offset.toLong()).toString()
            val value = weekItems.filter { it.startedAt.startsWith(day) }.sumOf { it.distanceM } / 1000.0
            BarChartView.Bar(labels[offset], value, day == today.toString())
        }
        view.findViewById<BarChartView>(R.id.weekBars).setBars(bars)

        val recover = view.findViewById<TextView>(R.id.tvRecover)
        recover.visibility = if (repo.prefs.loadActive().isNullOrBlank()) View.GONE else View.VISIBLE

        val recent = workouts.firstOrNull()
        val title = view.findViewById<TextView>(R.id.tvRecentTitle)
        val meta = view.findViewById<TextView>(R.id.tvRecentMeta)
        if (recent == null) {
            title.text = "还没有运动记录"
            meta.text = "完成一次运动后会显示在这里"
            view.findViewById<View>(R.id.cardRecent).setOnClickListener(null)
        } else {
            val sport = Sport.from(recent.sportType)
            title.text = sport.label + if (recent.sampleData) " · 示例" else ""
            val pace = Format.paceOrSpeed(sport, recent.avgPaceSec, recent.avgSpeedKmh)
            meta.text = "${Format.shortTime(recent.startedAt)}  ${Format.km(recent.distanceM)} 公里  ${Format.duration(recent.durationSec)}  $pace"
            view.findViewById<View>(R.id.cardRecent).setOnClickListener {
                startActivity(Intent(requireContext(), DetailActivity::class.java).putExtra("id", recent.clientId))
            }
        }
    }
}
