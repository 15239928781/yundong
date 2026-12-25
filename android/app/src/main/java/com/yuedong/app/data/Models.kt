package com.yuedong.app.data

data class Profile(
    var nickname: String = "跃动用户",
    var gender: String = "unknown",
    var birthday: String = "",
    var heightCm: Double? = null,
    var weightKg: Double? = null,
    var unitSystem: String = "metric"
)

data class Goals(
    var dailySteps: Int = 10000,
    var weeklyDistanceKm: Double = 30.0,
    var weeklyCount: Int = 4,
    var weeklyDurationMin: Int = 150,
    var reminderEnabled: Boolean = false,
    var reminderDays: String = "1,3,5",
    var reminderTime: String = "18:30",
    var sedentaryEnabled: Boolean = false,
    var goalNotifyEnabled: Boolean = true
)

data class TrackPoint(
    val seq: Int,
    val lat: Double,
    val lng: Double,
    val altitude: Double? = null,
    val accuracyM: Float? = null,
    val recordedAt: String,
    val speedMps: Float? = null
)

data class Split(
    val index: Int,
    val distanceM: Double,
    val durationSec: Int,
    val paceSec: Int?
)

data class Workout(
    val clientId: String,
    var serverId: Long? = null,
    val sportType: String,
    val startedAt: String,
    val endedAt: String,
    val durationSec: Int,
    val totalSec: Int,
    val pauseSec: Int,
    val distanceM: Double,
    val distanceEstimated: Boolean,
    val avgPaceSec: Int?,
    val avgSpeedKmh: Double?,
    val calories: Int?,
    val steps: Int?,
    val avgCadence: Int?,
    val avgHeartRate: Int? = null,
    val maxHeartRate: Int? = null,
    val elevationGainM: Double?,
    val locationName: String?,
    val feeling: String? = null,
    val note: String? = null,
    val simulated: Boolean = false,
    val sampleData: Boolean = false,
    var synced: Boolean = false,
    val points: MutableList<TrackPoint> = mutableListOf(),
    val splits: MutableList<Split> = mutableListOf()
)

data class ActiveWorkout(
    val clientId: String,
    val sportType: String,
    val startedAtMs: Long,
    val simulated: Boolean,
    val goalType: String,
    val goalValue: Double,
    val voiceEnabled: Boolean,
    val autoPause: Boolean,
    var paused: Boolean,
    var durationSec: Int,
    var pauseSec: Int,
    var distanceM: Double,
    var steps: Int,
    var calories: Int,
    var elevationGainM: Double,
    var lastLat: Double?,
    var lastLng: Double?,
    var lastAlt: Double?,
    val points: MutableList<TrackPoint> = mutableListOf()
)
