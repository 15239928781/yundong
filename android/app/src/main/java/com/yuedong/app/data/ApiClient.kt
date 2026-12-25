package com.yuedong.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

class ApiClient(private val prefs: Prefs) {
    fun health(): JSONObject = request("GET", "/api/health", null, auth = false)

    fun snapshot(): JSONObject = request("GET", "/api/sync", null)

    fun push(body: JSONObject): JSONObject = request("POST", "/api/sync", body)

    fun saveWorkout(body: JSONObject): JSONObject = request("POST", "/api/workouts", body)

    fun deleteWorkout(clientId: String): JSONObject = request("DELETE", "/api/workouts/$clientId", null)

    fun updateProfile(body: JSONObject): JSONObject = request("PUT", "/api/profile", body)

    fun updateGoals(body: JSONObject): JSONObject = request("PUT", "/api/goals", body)

    fun saveSteps(day: String, steps: Int): JSONObject =
        request("PUT", "/api/steps", JSONObject().put("day", day).put("steps", steps))

    fun deleteData(): JSONObject = request("DELETE", "/api/data", null)

    fun deleteAccount(): JSONObject = request("DELETE", "/api/account", null)

    private fun request(method: String, path: String, body: JSONObject?, auth: Boolean = true): JSONObject {
        val base = prefs.serverUrl
        if (base.isBlank()) throw IllegalStateException("尚未设置服务器地址")
        val url = URL(base + path)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 4000
            readTimeout = 8000
            setRequestProperty("Accept", "application/json")
            if (auth) setRequestProperty("X-Device-Id", prefs.deviceId)
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) {
                conn.outputStream.use { it.write(body.toString().toByteArray(StandardCharsets.UTF_8)) }
            }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.use { BufferedReader(InputStreamReader(it, StandardCharsets.UTF_8)).readText() }.orEmpty()
            val json = if (text.isBlank()) JSONObject() else JSONObject(text)
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException(json.optString("message", "服务器返回 ${conn.responseCode}"))
            }
            return json
        } finally {
            conn.disconnect()
        }
    }
}

fun workoutToJson(workout: Workout): JSONObject {
    val points = JSONArray()
    workout.points.forEach { p ->
        points.put(
            JSONObject()
                .put("seq", p.seq)
                .put("lat", p.lat)
                .put("lng", p.lng)
                .put("altitude", p.altitude ?: JSONObject.NULL)
                .put("accuracyM", p.accuracyM ?: JSONObject.NULL)
                .put("recordedAt", p.recordedAt)
                .put("speedMps", p.speedMps ?: JSONObject.NULL)
        )
    }
    val splits = JSONArray()
    workout.splits.forEach { s ->
        splits.put(
            JSONObject()
                .put("index", s.index)
                .put("distanceM", s.distanceM)
                .put("durationSec", s.durationSec)
                .put("paceSec", s.paceSec ?: JSONObject.NULL)
        )
    }
    return JSONObject()
        .put("clientId", workout.clientId)
        .put("sportType", workout.sportType)
        .put("startedAt", workout.startedAt)
        .put("endedAt", workout.endedAt)
        .put("durationSec", workout.durationSec)
        .put("totalSec", workout.totalSec)
        .put("pauseSec", workout.pauseSec)
        .put("distanceM", workout.distanceM)
        .put("distanceEstimated", workout.distanceEstimated)
        .put("avgPaceSec", workout.avgPaceSec ?: JSONObject.NULL)
        .put("avgSpeedKmh", workout.avgSpeedKmh ?: JSONObject.NULL)
        .put("calories", workout.calories ?: JSONObject.NULL)
        .put("steps", workout.steps ?: JSONObject.NULL)
        .put("avgCadence", workout.avgCadence ?: JSONObject.NULL)
        .put("avgHeartRate", JSONObject.NULL)
        .put("maxHeartRate", JSONObject.NULL)
        .put("elevationGainM", workout.elevationGainM ?: JSONObject.NULL)
        .put("locationName", workout.locationName ?: JSONObject.NULL)
        .put("feeling", workout.feeling ?: JSONObject.NULL)
        .put("note", workout.note ?: JSONObject.NULL)
        .put("simulated", workout.simulated)
        .put("points", points)
        .put("splits", splits)
}

fun workoutFromJson(json: JSONObject): Workout {
    val workout = Workout(
        clientId = json.optString("clientId"),
        serverId = if (json.has("id") && !json.isNull("id")) json.optLong("id") else null,
        sportType = json.optString("sportType"),
        startedAt = json.optString("startedAt"),
        endedAt = json.optString("endedAt"),
        durationSec = json.optInt("durationSec"),
        totalSec = json.optInt("totalSec"),
        pauseSec = json.optInt("pauseSec"),
        distanceM = json.optDouble("distanceM"),
        distanceEstimated = json.optBoolean("distanceEstimated"),
        avgPaceSec = json.optIntOrNull("avgPaceSec"),
        avgSpeedKmh = json.optDoubleOrNull("avgSpeedKmh"),
        calories = json.optIntOrNull("calories"),
        steps = json.optIntOrNull("steps"),
        avgCadence = json.optIntOrNull("avgCadence"),
        elevationGainM = json.optDoubleOrNull("elevationGainM"),
        locationName = json.optStringOrNull("locationName"),
        feeling = json.optStringOrNull("feeling"),
        note = json.optStringOrNull("note"),
        simulated = json.optBoolean("simulated"),
        sampleData = json.optBoolean("sampleData"),
        synced = true
    )
    val points = json.optJSONArray("points") ?: JSONArray()
    for (i in 0 until points.length()) {
        val p = points.getJSONObject(i)
        workout.points += TrackPoint(
            seq = p.optInt("seq", i + 1),
            lat = p.optDouble("lat"),
            lng = p.optDouble("lng"),
            altitude = p.optDoubleOrNull("altitude"),
            accuracyM = p.optDoubleOrNull("accuracyM")?.toFloat(),
            recordedAt = p.optString("recordedAt"),
            speedMps = p.optDoubleOrNull("speedMps")?.toFloat()
        )
    }
    val splits = json.optJSONArray("splits") ?: JSONArray()
    for (i in 0 until splits.length()) {
        val s = splits.getJSONObject(i)
        workout.splits += Split(
            index = s.optInt("index", i + 1),
            distanceM = s.optDouble("distanceM"),
            durationSec = s.optInt("durationSec"),
            paceSec = s.optIntOrNull("paceSec")
        )
    }
    return workout
}

fun JSONObject.optIntOrNull(key: String): Int? {
    if (!has(key) || isNull(key)) return null
    return optInt(key)
}

fun JSONObject.optStringOrNull(key: String): String? {
    if (!has(key) || isNull(key)) return null
    val value = optString(key)
    return value.ifBlank { null }
}
