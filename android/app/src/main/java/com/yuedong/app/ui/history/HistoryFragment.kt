package com.yuedong.app.ui.history

import android.content.Intent
import android.graphics.Typeface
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
import com.yuedong.app.data.Workout
import com.yuedong.app.ui.DetailActivity
import com.yuedong.app.ui.Format
import com.yuedong.app.ui.Refreshable
import com.yuedong.app.workout.Sport
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

class HistoryFragment : Fragment(), Refreshable {
    private var filter: String? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_history, container, false)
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
        val all = YuedongApp.instance.repo.workouts()
        val month = LocalDate.now().toString().take(7)
        val monthItems = all.filter { it.startedAt.startsWith(month) }
        view.findViewById<TextView>(R.id.tvMonthDistance).text = Format.km(monthItems.sumOf { it.distanceM }) + " 公里"
        view.findViewById<TextView>(R.id.tvMonthCount).text = monthItems.size.toString()
        view.findViewById<TextView>(R.id.tvMonthDuration).text = Format.duration(monthItems.sumOf { it.durationSec })

        val row = view.findViewById<LinearLayout>(R.id.filterRow)
        row.removeAllViews()
        listOf("全部" to null, "跑步" to "run", "步行" to "walk", "骑行" to "ride", "徒步" to "hike").forEach { (label, value) ->
            val chip = TextView(requireContext()).apply {
                text = label
                gravity = Gravity.CENTER
                setPadding(28, 16, 28, 16)
                val on = filter == value
                setBackgroundResource(if (on) R.drawable.bg_chip_on else R.drawable.bg_chip)
                setTextColor(ContextCompat.getColor(requireContext(), if (on) R.color.lime else R.color.text))
                setOnClickListener {
                    filter = value
                    refresh()
                }
            }
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.marginEnd = 12
            row.addView(chip, lp)
        }

        val filtered = all.filter { matches(it) }
        val list = view.findViewById<LinearLayout>(R.id.historyList)
        list.removeAllViews()
        if (filtered.isEmpty()) {
            list.addView(TextView(requireContext()).apply {
                text = "还没有符合条件的记录"
                setTextColor(ContextCompat.getColor(requireContext(), R.color.muted))
                setPadding(8, 24, 8, 24)
            })
            return
        }
        var lastGroup = ""
        filtered.forEach { workout ->
            val group = groupName(workout.startedAt.take(10))
            if (group != lastGroup) {
                lastGroup = group
                list.addView(TextView(requireContext()).apply {
                    text = group
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(ContextCompat.getColor(requireContext(), R.color.text))
                    setPadding(4, 18, 4, 8)
                })
            }
            list.addView(itemView(workout))
        }
    }

    private fun matches(workout: Workout): Boolean {
        return when (filter) {
            null -> true
            "run" -> workout.sportType == "outdoor_run" || workout.sportType == "indoor_run"
            else -> workout.sportType == filter
        }
    }

    private fun groupName(day: String): String {
        val date = LocalDate.parse(day)
        val today = LocalDate.now()
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return when {
            !date.isBefore(weekStart) -> "本周"
            !date.isBefore(weekStart.minusDays(7)) -> "上周"
            else -> "${date.monthValue}月"
        }
    }

    private fun itemView(workout: Workout): View {
        val sport = Sport.from(workout.sportType)
        val box = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card)
            setPadding(28, 24, 28, 24)
            setOnClickListener {
                startActivity(Intent(requireContext(), DetailActivity::class.java).putExtra("id", workout.clientId))
            }
        }
        val title = TextView(requireContext()).apply {
            text = sport.label + if (workout.sampleData) " · 示例" else if (workout.simulated) " · 模拟" else ""
            setTextColor(ContextCompat.getColor(requireContext(), R.color.text))
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
        }
        val meta = TextView(requireContext()).apply {
            val pace = Format.paceOrSpeed(sport, workout.avgPaceSec, workout.avgSpeedKmh) + Format.paceUnit(sport)
            text = "${Format.km(workout.distanceM)} 公里   ${Format.duration(workout.durationSec)}   $pace   ${workout.calories ?: 0} 千卡\n${Format.shortTime(workout.startedAt)}"
            setTextColor(ContextCompat.getColor(requireContext(), R.color.muted))
        }
        box.addView(title)
        box.addView(meta)
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.bottomMargin = 16
        box.layoutParams = lp
        return box
    }
}
