package com.yuedong.app.workout

import android.location.Location
import com.yuedong.app.data.ActiveWorkout
import com.yuedong.app.data.Split
import com.yuedong.app.data.TrackPoint
import com.yuedong.app.data.Workout
import com.yuedong.app.ui.Format
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

class WorkoutEngine {
    var active: ActiveWorkout? = null
        private set
    var sport: Sport = Sport.OUTDOOR_RUN
        private set
    var currentPaceSec: Int? = null
        private set
    var currentSpeedKmh: Double? = null
        private set
    var gpsStatus: String = "搜索中"
    var lastAccuracy: Float? = null
        private set
    var locked: Boolean = false
    var autoPaused: Boolean = false
        private set

    private var lastMoveMs: Long = 0
    private var splitStartDuration = 0
    private var splitStartDistance = 0.0
    private var nextSplitKm = 1
    val splits = mutableListOf<Split>()
    private var recent = ArrayDeque<Pair<Long, Double>>()
    private val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    val running: Boolean get() = active != null
    val paused: Boolean get() = active?.paused == true

    fun start(
        sport: Sport,
        simulated: Boolean,
        goalType: String,
        goalValue: Double,
        voiceEnabled: Boolean,
        autoPause: Boolean
    ) {
        this.sport = sport
        splits.clear()
        recent.clear()
        splitStartDuration = 0
        splitStartDistance = 0.0
        nextSplitKm = 1
        lastMoveMs = System.currentTimeMillis()
        autoPaused = false
        locked = false
        currentPaceSec = null
        currentSpeedKmh = null
        active = ActiveWorkout(
            clientId = UUID.randomUUID().toString(),
            sportType = sport.id,
            startedAtMs = System.currentTimeMillis(),
            simulated = simulated,
            goalType = goalType,
            goalValue = goalValue,
            voiceEnabled = voiceEnabled,
            autoPause = autoPause,
            paused = false,
            durationSec = 0,
            pauseSec = 0,
            distanceM = 0.0,
            steps = 0,
            calories = 0,
            elevationGainM = 0.0,
            lastLat = null,
            lastLng = null,
            lastAlt = null
        )
    }

    fun restore(saved: ActiveWorkout) {
        active = saved
        sport = Sport.from(saved.sportType)
        lastMoveMs = System.currentTimeMillis()
    }

    fun tick(weightKg: Double?) {
        val state = active ?: return
        if (state.paused) {
            state.pauseSec += 1
        } else {
            state.durationSec += 1
            state.calories = Format.calories(weightKg, sport, state.durationSec)
            if (state.autoPause && !state.simulated && sport.outdoor) {
                val idleMs = System.currentTimeMillis() - lastMoveMs
                if (idleMs > 8000 && state.durationSec > 15) {
                    state.paused = true
                    autoPaused = true
                }
            }
        }
        refreshPace()
    }

    fun pause(manual: Boolean = true) {
        active?.paused = true
        if (manual) autoPaused = false
    }

    fun resume() {
        active?.paused = false
        autoPaused = false
        lastMoveMs = System.currentTimeMillis()
    }

    fun onLocation(location: Location) {
        val state = active ?: return
        lastAccuracy = location.accuracy
        gpsStatus = when {
            location.accuracy <= 12f -> "GPS 良好"
            location.accuracy <= 30f -> "GPS 一般"
            else -> "GPS 较弱"
        }
        if (state.paused) return
        if (location.accuracy > 45f) return
        val lat = location.latitude
        val lng = location.longitude
        val lastLat = state.lastLat
        val lastLng = state.lastLng
        if (lastLat != null && lastLng != null) {
            val delta = Geo.distanceM(lastLat, lastLng, lat, lng)
            val maxJump = if (sport == Sport.RIDE) 80.0 else 45.0
            if (delta < 1.2) return
            if (delta > maxJump) return
            state.distanceM += delta
            if (delta >= 2.0) lastMoveMs = System.currentTimeMillis()
            if (autoPaused && delta >= 3.0) resume()
            val alt = if (location.hasAltitude()) location.altitude else null
            if (alt != null && state.lastAlt != null) {
                val rise = alt - state.lastAlt!!
                if (rise > 0.8 && rise < 20) state.elevationGainM += rise
            }
            state.lastAlt = alt ?: state.lastAlt
        }
        state.lastLat = lat
        state.lastLng = lng
        state.points += TrackPoint(
            seq = state.points.size + 1,
            lat = lat,
            lng = lng,
            altitude = if (location.hasAltitude()) location.altitude else null,
            accuracyM = location.accuracy,
            recordedAt = LocalDateTime.now().format(fmt),
            speedMps = if (location.hasSpeed()) location.speed else null
        )
        recent.addLast(System.currentTimeMillis() to state.distanceM)
        while (recent.size > 20) recent.removeFirst()
        maybeSplit()
        refreshPace()
    }

    fun onSimulatedStep(lat: Double, lng: Double, stepDelta: Int) {
        val fake = Location("simulation").apply {
            latitude = lat
            longitude = lng
            accuracy = 6f
            altitude = 12.0
            speed = if (sport == Sport.RIDE) 5.2f else 2.6f
        }
        onLocation(fake)
        addSteps(stepDelta)
        gpsStatus = "模拟定位"
    }

    fun addSteps(delta: Int) {
        val state = active ?: return
        if (delta <= 0 || state.paused) return
        state.steps += delta
        if (!sport.outdoor || sport == Sport.INDOOR_RUN) {
            // indoor distance is estimated later from steps
        }
        if (sport == Sport.INDOOR_RUN) {
            lastMoveMs = System.currentTimeMillis()
        }
    }

    fun applyIndoorDistance(heightCm: Double?) {
        val state = active ?: return
        if (sport.outdoor && !state.simulated) return
        if (sport == Sport.INDOOR_RUN || !sport.outdoor) {
            state.distanceM = state.steps * Format.strideM(heightCm, sport)
            maybeSplit()
        }
    }

    fun goalReached(): Boolean {
        val state = active ?: return false
        return when (state.goalType) {
            "distance" -> state.distanceM >= state.goalValue * 1000
            "duration" -> state.durationSec >= state.goalValue * 60
            "calorie" -> state.calories >= state.goalValue
            else -> false
        }
    }

    fun finish(heightCm: Double?, weightKg: Double?): Workout? {
        val state = active ?: return null
        applyIndoorDistance(heightCm)
        val ended = System.currentTimeMillis()
        val started = LocalDateTime.ofInstant(Instant.ofEpochMilli(state.startedAtMs), ZoneId.systemDefault())
        val endedAt = LocalDateTime.ofInstant(Instant.ofEpochMilli(ended), ZoneId.systemDefault())
        val duration = max(state.durationSec, 1)
        val distance = state.distanceM
        val pace = if (sport.usesPace && distance >= 20) ((duration / (distance / 1000.0)).roundToInt()) else null
        val speed = if (distance >= 20) (distance / 1000.0) / (duration / 3600.0) else null
        val cadence = if (state.steps > 0 && duration > 0) (state.steps * 60.0 / duration).roundToInt() else null
        if (distance - splitStartDistance >= 50) {
            val splitDist = distance - splitStartDistance
            val splitDur = max(duration - splitStartDuration, 1)
            splits += Split(
                index = nextSplitKm,
                distanceM = splitDist,
                durationSec = splitDur,
                paceSec = if (sport.usesPace) ((splitDur / (splitDist / 1000.0)).roundToInt()) else null
            )
        }
        val workout = Workout(
            clientId = state.clientId,
            sportType = sport.id,
            startedAt = started.format(fmt),
            endedAt = endedAt.format(fmt),
            durationSec = state.durationSec,
            totalSec = state.durationSec + state.pauseSec,
            pauseSec = state.pauseSec,
            distanceM = distance,
            distanceEstimated = !sport.outdoor,
            avgPaceSec = pace,
            avgSpeedKmh = speed,
            calories = Format.calories(weightKg, sport, state.durationSec),
            steps = if (sport == Sport.RIDE) null else state.steps,
            avgCadence = cadence,
            elevationGainM = if (sport.outdoor) state.elevationGainM else null,
            locationName = when {
                state.simulated -> "模拟定位（调试）"
                !sport.outdoor -> "室内"
                else -> "户外轨迹"
            },
            simulated = state.simulated,
            synced = false,
            points = state.points.toMutableList(),
            splits = splits.toMutableList()
        )
        active = null
        return workout
    }

    fun discard() {
        active = null
        splits.clear()
    }

    private fun maybeSplit() {
        val state = active ?: return
        while (state.distanceM >= nextSplitKm * 1000.0) {
            val splitDur = max(state.durationSec - splitStartDuration, 1)
            splits += Split(nextSplitKm, 1000.0, splitDur, if (sport.usesPace) splitDur else null)
            splitStartDuration = state.durationSec
            splitStartDistance = nextSplitKm * 1000.0
            nextSplitKm += 1
        }
    }

    private fun refreshPace() {
        val state = active ?: return
        if (recent.size >= 2) {
            val first = recent.first()
            val last = recent.last()
            val dt = (last.first - first.first) / 1000.0
            val dd = last.second - first.second
            if (dt >= 4 && dd > 3) {
                currentSpeedKmh = (dd / dt) * 3.6
                currentPaceSec = if (dd > 0) ((dt / (dd / 1000.0)).roundToInt()) else null
                return
            }
        }
        if (state.durationSec > 0 && state.distanceM > 20) {
            currentSpeedKmh = (state.distanceM / 1000.0) / (state.durationSec / 3600.0)
            currentPaceSec = ((state.durationSec / (state.distanceM / 1000.0)).roundToInt())
        }
    }
}
