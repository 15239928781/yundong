package com.yuedong.app.ui.stats

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.yuedong.app.R
import com.yuedong.app.YuedongApp
import com.yuedong.app.ui.Format
import com.yuedong.app.ui.Refreshable
import com.yuedong.app.ui.widget.BarChartView
import com.yuedong.app.ui.widget.DonutChartView
import com.yuedong.app.workout.Sport
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

class StatsFragment : Fragment(), Refreshable {
    private var period = "week"

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_stats, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun refresh() {
        val view = view ?: return
        val row = view.findViewById<LinearLayout>(R.id.periodRow)
        row.removeAllViews()
        listOf("周" to "week", "月" to "month", "年" to "year", "总" to "all").forEach { (label, value) ->
            val tab = TextView(requireContext()).apply {
                text = label
                gravity = Gravity.CENTER
                val on = period == value
                setTextColor(ContextCompat.getColor(requireContext(), if (on) R.color.dark_green else R.color.muted))
                paint.isFakeBoldText = on
                setOnClickListener {
                    period = value
                    refresh()
                }
            }
            row.addView(tab, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        }

        val today = LocalDate.now()
        val start = when (period) {
            "month" -> today.withDayOfMonth(1)
            "year" -> today.withDayOfYear(1)
            "all" -> LocalDate.of(2000, 1, 1)
            else -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        }
        val end = when (period) {
            "month" -> start.plusMonths(1)
            "year" -> start.plusYears(1)
            "all" -> today.plusDays(1)
            else -> start.plusDays(7)
        }
        val items = YuedongApp.instance.repo.workouts().filter {
            val day = it.startedAt.take(10)
            day >= start.toString() && day < end.toString()
        }
        view.findViewById<TextView>(R.id.tvPeriodLabel).text = when (period) {
            "month" -> "${today.monthValue}月"
            "year" -> "${today.year}年"
            "all" -> "全部记录"
            else -> "${start.monthValue}月${start.dayOfMonth}日 – ${start.plusDays(6).monthValue}月${start.plusDays(6).dayOfMonth}日"
        }
        view.findViewById<TextView>(R.id.tvPeriodDistance).text = Format.km(items.sumOf { it.distanceM }) + " 公里"
        view.findViewById<TextView>(R.id.tvStatCount).text = "运动次数\n${items.size} 次"
        view.findViewById<TextView>(R.id.tvStatDuration).text = "总时长\n${Format.duration(items.sumOf { it.durationSec })}"
        view.findViewById<TextView>(R.id.tvStatKcal).text = "消耗\n${items.sumOf { it.calories ?: 0 }} 千卡"

        val bars = when (period) {
            "week" -> (0..6).map { offset ->
                val day = start.plusDays(offset.toLong())
                val value = items.filter { it.startedAt.startsWith(day.toString()) }.sumOf { it.distanceM } / 1000.0
                BarChartView.Bar(listOf("一", "二", "三", "四", "五", "六", "日")[offset], value, day == today)
            }
            "month" -> (1..today.lengthOfMonth()).map { dayNum ->
                val day = start.withDayOfMonth(dayNum)
                val value = items.filter { it.startedAt.startsWith(day.toString()) }.sumOf { it.distanceM } / 1000.0
                BarChartView.Bar(if (dayNum % 5 == 1) dayNum.toString() else "", value, day == today)
            }
            "year" -> (1..12).map { month ->
                val value = items.filter { it.startedAt.startsWith("%04d-%02d".format(today.year, month)) }.sumOf { it.distanceM } / 1000.0
                BarChartView.Bar(month.toString(), value, month == today.monthValue)
            }
            else -> {
                val years = items.map { it.startedAt.take(4) }.distinct().sorted()
                if (years.isEmpty()) listOf(BarChartView.Bar("总", 0.0))
                else years.map { year ->
                    BarChartView.Bar(year, items.filter { it.startedAt.startsWith(year) }.sumOf { it.distanceM } / 1000.0)
                }
            }
        }
        view.findViewById<BarChartView>(R.id.statsBars).setBars(bars)

        val groups = listOf(
            "户外跑步" to items.filter { it.sportType == "outdoor_run" }.sumOf { it.distanceM },
            "室内跑步" to items.filter { it.sportType == "indoor_run" }.sumOf { it.distanceM },
            "步行" to items.filter { it.sportType == "walk" }.sumOf { it.distanceM },
            "骑行" to items.filter { it.sportType == "ride" }.sumOf { it.distanceM },
            "徒步" to items.filter { it.sportType == "hike" }.sumOf { it.distanceM }
        )
        val colors = listOf(0xFF1E4A38.toInt(), 0xFF7BCB2A.toInt(), 0xFF2BB3A3.toInt(), 0xFF4C7DFF.toInt(), 0xFFE39A3C.toInt())
        val donut = view.findViewById<DonutChartView>(R.id.donut)
        donut.centerText = items.size.toString()
        donut.setSlices(groups.mapIndexed { index, pair -> DonutChartView.Slice(pair.second, colors[index]) })
        view.findViewById<TextView>(R.id.tvDistribution).text =
            "运动类型分布\n" + groups.joinToString("\n") { "${it.first}  ${Format.km(it.second)} 公里" }

        val all = YuedongApp.instance.repo.workouts()
        val farthest = all.maxOfOrNull { it.distanceM } ?: 0.0
        val bestPace = all.filter { Sport.from(it.sportType).usesPace && (it.distanceM >= 1000) }
            .mapNotNull { it.avgPaceSec }.minOrNull()
        val best5k = all.filter { (it.sportType == "outdoor_run" || it.sportType == "indoor_run") && it.distanceM >= 5000 }
            .minOfOrNull { it.durationSec }
        view.findViewById<TextView>(R.id.tvBestDistance).text = "最远距离\n${Format.km(farthest)} 公里"
        view.findViewById<TextView>(R.id.tvBest5k).text = "5 公里最快\n${if (best5k == null) "--" else Format.duration(best5k)}"
        view.findViewById<TextView>(R.id.tvBestPace).text = "最快配速\n${Format.pace(bestPace)}"
    }
}
