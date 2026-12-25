package com.yuedong.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

class Repository(context: Context) {
    val prefs = Prefs(context)
    val db = LocalDb(context)
    private val api = ApiClient(prefs)

    fun workouts(): List<Workout> = db.list()

    fun workout(clientId: String): Workout? = db.get(clientId)

    fun saveWorkout(workout: Workout) {
        db.upsert(workout.copy(synced = false))
    }

    fun deleteWorkout(clientId: String) {
        db.delete(clientId)
        val deleted = prefs.deletedIds()
        deleted += clientId
        prefs.saveDeleted(deleted)
    }

    fun profile(): Profile = prefs.loadProfile()

    fun saveProfile(profile: Profile) = prefs.saveProfile(profile)

    fun goals(): Goals = prefs.loadGoals()

    fun saveGoals(goals: Goals) = prefs.saveGoals(goals)

    fun syncNow(): String {
        if (prefs.serverUrl.isBlank()) {
            prefs.lastSyncMessage = "未设置服务器，记录仅保存在本机"
            return prefs.lastSyncMessage
        }
        return try {
            api.health()
            val deleted = prefs.deletedIds()
            deleted.forEach { id ->
                try {
                    api.deleteWorkout(id)
                } catch (_: Exception) {
                }
            }
            prefs.saveDeleted(emptySet())

            db.unsynced().forEach { workout ->
                val saved = api.saveWorkout(workoutToJson(workout))
                db.markSynced(workout.clientId, if (saved.has("id")) saved.optLong("id") else null)
            }

            api.updateProfile(profileJson(prefs.loadProfile()))
            api.updateGoals(goalsJson(prefs.loadGoals()))
            api.saveSteps(LocalDate.now().toString(), prefs.todaySteps)

            val snapshot = api.snapshot()
            val remote = snapshot.optJSONArray("workouts") ?: JSONArray()
            val localIds = db.list().map { it.clientId }.toSet()
            for (i in 0 until remote.length()) {
                val item = workoutFromJson(remote.getJSONObject(i))
                if (item.clientId.isNotBlank() && item.clientId !in localIds) {
                    db.upsert(item.copy(synced = true))
                }
            }
            mergeRemoteProfile(snapshot.optJSONObject("profile"))
            mergeRemoteGoals(snapshot.optJSONObject("goals"))
            prefs.lastSyncMessage = "已同步 · ${java.time.LocalTime.now().withNano(0)}"
            prefs.lastSyncMessage
        } catch (ex: Exception) {
            prefs.lastSyncMessage = "同步失败，记录已保存在本机"
            prefs.lastSyncMessage + "：" + (ex.message ?: "无法连接服务器")
        }
    }

    fun testServer(): String {
        return try {
            val health = api.health()
            if (health.optBoolean("ok")) "连接成功，数据库 ${health.optString("database")}"
            else "服务器已响应，但健康检查未通过"
        } catch (ex: Exception) {
            "连接失败：${ex.message ?: "无法访问服务器"}"
        }
    }

    fun deleteAllLocalAndRemote(): String {
        db.deleteAll()
        return try {
            if (prefs.serverUrl.isNotBlank()) api.deleteData()
            "运动数据已删除"
        } catch (_: Exception) {
            "本地数据已删除，服务器暂时不可达"
        }
    }

    private fun mergeRemoteProfile(json: JSONObject?) {
        if (json == null) return
        val local = prefs.loadProfile()
        if (local.nickname == "跃动用户" && json.optString("nickname").isNotBlank()) {
            prefs.saveProfile(
                Profile(
                    nickname = json.optString("nickname", local.nickname),
                    gender = json.optString("gender", local.gender),
                    birthday = json.optString("birthday", local.birthday),
                    heightCm = json.optDoubleOrNull("heightCm") ?: local.heightCm,
                    weightKg = json.optDoubleOrNull("weightKg") ?: local.weightKg,
                    unitSystem = json.optString("unitSystem", local.unitSystem)
                )
            )
        }
    }

    private fun mergeRemoteGoals(json: JSONObject?) {
        if (json == null) return
        val local = prefs.loadGoals()
        if (local == Goals()) {
            prefs.saveGoals(
                Goals(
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
            )
        }
    }

    companion object {
        fun profileJson(profile: Profile) = JSONObject()
            .put("nickname", profile.nickname)
            .put("gender", profile.gender)
            .put("birthday", profile.birthday)
            .put("heightCm", profile.heightCm ?: JSONObject.NULL)
            .put("weightKg", profile.weightKg ?: JSONObject.NULL)
            .put("unitSystem", profile.unitSystem)

        fun goalsJson(goals: Goals) = JSONObject()
            .put("dailySteps", goals.dailySteps)
            .put("weeklyDistanceKm", goals.weeklyDistanceKm)
            .put("weeklyCount", goals.weeklyCount)
            .put("weeklyDurationMin", goals.weeklyDurationMin)
            .put("reminderEnabled", goals.reminderEnabled)
            .put("reminderDays", goals.reminderDays)
            .put("reminderTime", goals.reminderTime)
            .put("sedentaryEnabled", goals.sedentaryEnabled)
            .put("goalNotifyEnabled", goals.goalNotifyEnabled)
    }
}
