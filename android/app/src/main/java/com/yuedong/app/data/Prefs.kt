package com.yuedong.app.data

import android.content.Context
import org.json.JSONObject
import java.util.UUID

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("yuedong", Context.MODE_PRIVATE)

    var onboardingDone: Boolean
        get() = sp.getBoolean("onboarding", false)
        set(value) { sp.edit().putBoolean("onboarding", value).apply() }

    var deviceId: String
        get() {
            val existing = sp.getString("deviceId", null)
            if (!existing.isNullOrBlank()) return existing
            val created = "phone-" + UUID.randomUUID().toString()
            sp.edit().putString("deviceId", created).apply()
            return created
        }
        set(value) { sp.edit().putString("deviceId", value).apply() }

    var serverUrl: String
        get() = sp.getString("serverUrl", "") ?: ""
        set(value) { sp.edit().putString("serverUrl", value.trim().trimEnd('/')).apply() }

    var lastSport: String
        get() = sp.getString("lastSport", "outdoor_run") ?: "outdoor_run"
        set(value) { sp.edit().putString("lastSport", value).apply() }

    var countdownEnabled: Boolean
        get() = sp.getBoolean("countdown", true)
        set(value) { sp.edit().putBoolean("countdown", value).apply() }

    var voiceEnabled: Boolean
        get() = sp.getBoolean("voice", true)
        set(value) { sp.edit().putBoolean("voice", value).apply() }

    var autoPause: Boolean
        get() = sp.getBoolean("autoPause", true)
        set(value) { sp.edit().putBoolean("autoPause", value).apply() }

    var simulationDefault: Boolean
        get() = sp.getBoolean("simulation", false)
        set(value) { sp.edit().putBoolean("simulation", value).apply() }

    var lastSyncMessage: String
        get() = sp.getString("lastSync", "尚未同步") ?: "尚未同步"
        set(value) { sp.edit().putString("lastSync", value).apply() }

    var stepBaseline: Long
        get() = sp.getLong("stepBaseline", -1L)
        set(value) { sp.edit().putLong("stepBaseline", value).apply() }

    var stepBaselineDay: String
        get() = sp.getString("stepDay", "") ?: ""
        set(value) { sp.edit().putString("stepDay", value).apply() }

    var todaySteps: Int
        get() = sp.getInt("todaySteps", 0)
        set(value) { sp.edit().putInt("todaySteps", value).apply() }

    fun saveProfile(profile: Profile) {
        val json = JSONObject()
            .put("nickname", profile.nickname)
            .put("gender", profile.gender)
            .put("birthday", profile.birthday)
            .put("heightCm", profile.heightCm ?: JSONObject.NULL)
            .put("weightKg", profile.weightKg ?: JSONObject.NULL)
            .put("unitSystem", profile.unitSystem)
        sp.edit().putString("profile", json.toString()).apply()
    }

    fun loadProfile(): Profile {
        val raw = sp.getString("profile", null) ?: return Profile()
        val json = JSONObject(raw)
        return Profile(
            nickname = json.optString("nickname", "跃动用户"),
            gender = json.optString("gender", "unknown"),
            birthday = json.optString("birthday", ""),
            heightCm = json.optDoubleOrNull("heightCm"),
            weightKg = json.optDoubleOrNull("weightKg"),
            unitSystem = json.optString("unitSystem", "metric")
        )
    }

    fun saveGoals(goals: Goals) {
        val json = JSONObject()
            .put("dailySteps", goals.dailySteps)
            .put("weeklyDistanceKm", goals.weeklyDistanceKm)
            .put("weeklyCount", goals.weeklyCount)
            .put("weeklyDurationMin", goals.weeklyDurationMin)
            .put("reminderEnabled", goals.reminderEnabled)
            .put("reminderDays", goals.reminderDays)
            .put("reminderTime", goals.reminderTime)
            .put("sedentaryEnabled", goals.sedentaryEnabled)
            .put("goalNotifyEnabled", goals.goalNotifyEnabled)
        sp.edit().putString("goals", json.toString()).apply()
    }

    fun loadGoals(): Goals {
        val raw = sp.getString("goals", null) ?: return Goals()
        val json = JSONObject(raw)
        return Goals(
            dailySteps = json.optInt("dailySteps", 10000),
            weeklyDistanceKm = json.optDouble("weeklyDistanceKm", 30.0),
            weeklyCount = json.optInt("weeklyCount", 4),
            weeklyDurationMin = json.optInt("weeklyDurationMin", 150),
            reminderEnabled = json.optBoolean("reminderEnabled", false),
            reminderDays = json.optString("reminderDays", "1,3,5"),
            reminderTime = json.optString("reminderTime", "18:30"),
            sedentaryEnabled = json.optBoolean("sedentaryEnabled", false),
            goalNotifyEnabled = json.optBoolean("goalNotifyEnabled", true)
        )
    }

    fun saveActive(json: String?) {
        sp.edit().putString("activeWorkout", json).apply()
    }

    fun loadActive(): String? = sp.getString("activeWorkout", null)

    fun deletedIds(): MutableSet<String> =
        sp.getStringSet("deleted", emptySet())?.toMutableSet() ?: mutableSetOf()

    fun saveDeleted(ids: Set<String>) {
        sp.edit().putStringSet("deleted", ids).apply()
    }
}

fun JSONObject.optDoubleOrNull(key: String): Double? {
    if (!has(key) || isNull(key)) return null
    val value = optDouble(key, Double.NaN)
    return if (value.isNaN()) null else value
}
