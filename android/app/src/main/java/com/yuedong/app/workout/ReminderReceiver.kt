package com.yuedong.app.workout

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.yuedong.app.R
import com.yuedong.app.YuedongApp
import com.yuedong.app.ui.MainActivity
import java.util.Calendar

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val goals = YuedongApp.instance.repo.goals()
        if (!goals.reminderEnabled) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("remind", "运动提醒", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(
            context, 1, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        manager.notify(
            88,
            NotificationCompat.Builder(context, "remind")
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle("跃动提醒")
                .setContentText("到了设定的运动时间，出去动一动吧。")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
        )
        ReminderScheduler.reschedule(context)
    }
}

object ReminderScheduler {
    fun reschedule(context: Context) {
        val goals = YuedongApp.instance.repo.goals()
        val alarm = context.getSystemService(AlarmManager::class.java)
        val pending = PendingIntent.getBroadcast(
            context, 77, Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarm.cancel(pending)
        if (!goals.reminderEnabled) return
        val parts = goals.reminderTime.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: 18
        val minute = parts.getOrNull(1)?.toIntOrNull() ?: 30
        val days = goals.reminderDays.split(",").mapNotNull { it.toIntOrNull() }.toSet()
        val cal = Calendar.getInstance()
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, minute)
        if (cal.timeInMillis <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_YEAR, 1)
        var guard = 0
        while (guard < 8) {
            val dow = when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 1
                Calendar.TUESDAY -> 2
                Calendar.WEDNESDAY -> 3
                Calendar.THURSDAY -> 4
                Calendar.FRIDAY -> 5
                Calendar.SATURDAY -> 6
                else -> 7
            }
            if (days.isEmpty() || dow in days) break
            cal.add(Calendar.DAY_OF_YEAR, 1)
            guard++
        }
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pending)
    }
}
