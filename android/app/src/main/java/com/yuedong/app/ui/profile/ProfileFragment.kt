package com.yuedong.app.ui.profile

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import com.yuedong.app.R
import com.yuedong.app.YuedongApp
import com.yuedong.app.ui.Format
import com.yuedong.app.ui.GoalsActivity
import com.yuedong.app.ui.PrivacyActivity
import com.yuedong.app.ui.ProfileEditActivity
import com.yuedong.app.ui.Refreshable
import com.yuedong.app.ui.SettingsActivity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

class ProfileFragment : Fragment(), Refreshable {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_profile, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.findViewById<View>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(requireContext(), SettingsActivity::class.java))
        }
        view.findViewById<View>(R.id.btnEdit).setOnClickListener {
            startActivity(Intent(requireContext(), ProfileEditActivity::class.java))
        }
        view.findViewById<View>(R.id.rowProfile).setOnClickListener {
            startActivity(Intent(requireContext(), ProfileEditActivity::class.java))
        }
        view.findViewById<View>(R.id.rowGoals).setOnClickListener {
            startActivity(Intent(requireContext(), GoalsActivity::class.java))
        }
        view.findViewById<View>(R.id.cardWeekGoal).setOnClickListener {
            startActivity(Intent(requireContext(), GoalsActivity::class.java))
        }
        view.findViewById<View>(R.id.rowPrivacy).setOnClickListener {
            startActivity(Intent(requireContext(), PrivacyActivity::class.java))
        }
        view.findViewById<View>(R.id.rowDevice).setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("设备与心率")
                .setMessage("第一版还没有接入蓝牙心率设备。没有真实心率来源时，运动中和详情页都会显示 --，不会生成虚假心率。")
                .setPositiveButton("知道了", null)
                .show()
        }
        view.findViewById<View>(R.id.rowSync).setOnClickListener {
            Toast.makeText(requireContext(), "正在同步…", Toast.LENGTH_SHORT).show()
            Thread {
                val message = YuedongApp.instance.repo.syncNow()
                activity?.runOnUiThread {
                    Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                    refresh()
                }
            }.start()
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
        val workouts = repo.workouts()
        view.findViewById<TextView>(R.id.tvAvatar).text = profile.nickname.take(1)
        view.findViewById<TextView>(R.id.tvName).text = profile.nickname
        view.findViewById<TextView>(R.id.tvProfileHint).text =
            if (profile.weightKg == null) "请完善身高体重，便于估算消耗" else "资料待完善时可随时编辑"
        view.findViewById<TextView>(R.id.tvTotalDistance).text = "${Format.km(workouts.sumOf { it.distanceM })}\n总距离(公里)"
        view.findViewById<TextView>(R.id.tvTotalCount).text = "${workouts.size}\n运动次数"
        view.findViewById<TextView>(R.id.tvTotalDuration).text = "${Format.duration(workouts.sumOf { it.durationSec })}\n总时长"
        val weekStart = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()
        val week = workouts.filter { it.startedAt.take(10) >= weekStart }
        view.findViewById<TextView>(R.id.tvWeekGoal).text =
            "${Format.km(week.sumOf { it.distanceM })} / ${goals.weeklyDistanceKm.toInt()} 公里    运动 ${week.size} / ${goals.weeklyCount} 次"
        view.findViewById<TextView>(R.id.rowSync).text = "数据同步 · ${repo.prefs.lastSyncMessage}"
    }
}
