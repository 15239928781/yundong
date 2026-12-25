package com.yuedong.app.ui

import com.yuedong.app.workout.Sport
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

object Format {
    private val dateTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val day = DateTimeFormatter.ofPattern("M月d日")
    private val weekdays = arrayOf("星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日")

    fun now(): String = LocalDateTime.now().format(dateTime)

    fun todayLabel(): String {
        val today = LocalDate.now()
        return "${today.monthValue}月${today.dayOfMonth}日 ${weekdays[today.dayOfWeek.value - 1]}"
    }

    fun km(meters: Double): String = String.format(Locale.CHINA, "%.2f", meters / 1000.0)

    fun km1(meters: Double): String = String.format(Locale.CHINA, "%.1f", meters / 1000.0)

    fun duration(sec: Int): String {
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val s = sec % 60
        return if (h > 0) String.format(Locale.CHINA, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.CHINA, "%02d:%02d", m, s)
    }

    fun durationLong(sec: Int): String {
        val h = sec / 3600
        val m = (sec % 3600) / 60
        return if (h > 0) String.format(Locale.CHINA, "%d:%02d", h, m) else "${m} 分钟"
    }

    fun pace(secPerKm: Int?): String {
        if (secPerKm == null || secPerKm <= 0 || secPerKm > 60 * 30) return "--"
        val m = secPerKm / 60
        val s = secPerKm % 60
        return String.format(Locale.CHINA, "%d'%02d\"", m, s)
    }

    fun speed(kmh: Double?): String {
        if (kmh == null || kmh <= 0.1) return "--"
        return String.format(Locale.CHINA, "%.1f", kmh)
    }

    fun paceOrSpeed(sport: Sport, paceSec: Int?, speedKmh: Double?): String {
        return if (sport.usesPace) pace(paceSec) else speed(speedKmh)
    }

    fun paceUnit(sport: Sport): String = if (sport.usesPace) "/公里" else "公里/时"

    fun greeting(): String {
        val hour = LocalDateTime.now().hour
        return when {
            hour < 11 -> "早上好"
            hour < 14 -> "中午好"
            hour < 18 -> "下午好"
            else -> "晚上好"
        }
    }

    fun shortTime(startedAt: String): String {
        return try {
            val dt = LocalDateTime.parse(startedAt, dateTime)
            val today = LocalDate.now()
            when (dt.toLocalDate()) {
                today -> "今天 " + dt.format(DateTimeFormatter.ofPattern("HH:mm"))
                today.minusDays(1) -> "昨天 " + dt.format(DateTimeFormatter.ofPattern("HH:mm"))
                else -> dt.format(DateTimeFormatter.ofPattern("M月d日 HH:mm"))
            }
        } catch (_: Exception) {
            startedAt
        }
    }

    fun monthDay(startedAt: String): String {
        return try {
            LocalDateTime.parse(startedAt, dateTime).format(day)
        } catch (_: Exception) {
            startedAt
        }
    }

    fun calories(weightKg: Double?, sport: Sport, durationSec: Int): Int {
        val weight = weightKg ?: 60.0
        return (sport.met * weight * (durationSec / 3600.0)).roundToInt().coerceAtLeast(0)
    }

    fun strideM(heightCm: Double?, sport: Sport): Double {
        val height = heightCm ?: 170.0
        val factor = when (sport) {
            Sport.WALK, Sport.HIKE -> 0.415
            Sport.RIDE -> 0.0
            else -> 0.45
        }
        return (height * factor / 100.0).coerceAtLeast(0.4)
    }
}
