package com.yuedong.app.workout

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import com.yuedong.app.R
import com.yuedong.app.YuedongApp
import com.yuedong.app.data.ActiveWorkout
import com.yuedong.app.data.TrackPoint
import com.yuedong.app.ui.Format
import com.yuedong.app.ui.LiveWorkoutActivity
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

class WorkoutService : Service(), LocationListener, SensorEventListener, TextToSpeech.OnInitListener {
    inner class LocalBinder : Binder() {
        fun service(): WorkoutService = this@WorkoutService
    }

    val engine = WorkoutEngine()
    private val binder = LocalBinder()
    private val handler = Handler(Looper.getMainLooper())
    private var locationManager: LocationManager? = null
    private var sensorManager: SensorManager? = null
    private var tts: TextToSpeech? = null
    private var lastAnnouncedKm = 0
    private var goalAnnounced = false
    private var lastStepCounter: Float? = null
    private var simAngle = 0.0
    private var simLat = 31.2304
    private var simLng = 121.4737
    private var persistTick = 0
    var listener: (() -> Unit)? = null

    private val ticker = object : Runnable {
        override fun run() {
            val repo = YuedongApp.instance.repo
            if (engine.running) {
                engine.tick(repo.profile().weightKg)
                if (engine.active?.simulated == true && engine.active?.paused != true) {
                    advanceSimulation()
                }
                engine.applyIndoorDistance(repo.profile().heightCm)
                maybeSpeak()
                persistTick++
                if (persistTick % 5 == 0) persistActive()
                updateNotification()
                listener?.invoke()
                handler.postDelayed(this, 1000)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        locationManager = getSystemService(LOCATION_SERVICE) as LocationManager
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        tts = TextToSpeech(this, this)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val sport = Sport.from(intent.getStringExtra(EXTRA_SPORT))
                engine.start(
                    sport = sport,
                    simulated = intent.getBooleanExtra(EXTRA_SIM, false),
                    goalType = intent.getStringExtra(EXTRA_GOAL_TYPE) ?: "free",
                    goalValue = intent.getDoubleExtra(EXTRA_GOAL_VALUE, 0.0),
                    voiceEnabled = intent.getBooleanExtra(EXTRA_VOICE, true),
                    autoPause = intent.getBooleanExtra(EXTRA_AUTO_PAUSE, true)
                )
                startInForeground()
                startSensors()
                persistActive()
                handler.removeCallbacks(ticker)
                handler.post(ticker)
            }
            ACTION_RESTORE -> {
                restoreIfNeeded()
                if (engine.running) {
                    startInForeground()
                    startSensors()
                    handler.removeCallbacks(ticker)
                    handler.post(ticker)
                }
            }
            ACTION_STOP -> stopSelfSafely()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        stopSensors()
        tts?.shutdown()
        super.onDestroy()
    }

    fun pause() {
        engine.pause(true)
        persistActive()
        listener?.invoke()
    }

    fun resume() {
        engine.resume()
        persistActive()
        listener?.invoke()
    }

    fun finishWorkout() = engine.finish(
        YuedongApp.instance.repo.profile().heightCm,
        YuedongApp.instance.repo.profile().weightKg
    ).also {
        YuedongApp.instance.repo.prefs.saveActive(null)
        stopSensors()
        handler.removeCallbacks(ticker)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    fun discard() {
        engine.discard()
        YuedongApp.instance.repo.prefs.saveActive(null)
        stopSensors()
        handler.removeCallbacks(ticker)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onLocationChanged(location: Location) {
        if (engine.active?.simulated == true) return
        engine.onLocation(location)
        listener?.invoke()
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_STEP_COUNTER) return
        val total = event.values[0]
        val last = lastStepCounter
        lastStepCounter = total
        if (last != null) {
            val delta = (total - last).toInt()
            engine.addSteps(delta)
        }
        updateTodaySteps(total)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.CHINA
        }
    }

    private fun startInForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFY_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFY_ID, notification)
        }
    }

    private fun startSensors() {
        val simulated = engine.active?.simulated == true
        val outdoor = engine.sport.outdoor
        if (!simulated && outdoor) {
            try {
                locationManager?.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 1f, this)
                locationManager?.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2000L, 2f, this)
            } catch (_: SecurityException) {
                engine.gpsStatus = "未获得定位权限"
            }
        } else if (simulated) {
            engine.gpsStatus = "模拟定位"
        } else {
            engine.gpsStatus = "室内模式"
        }
        sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    private fun stopSensors() {
        locationManager?.removeUpdates(this)
        sensorManager?.unregisterListener(this)
    }

    private fun advanceSimulation() {
        simAngle += if (engine.sport == Sport.RIDE) 0.045 else 0.028
        val radius = 0.0032
        simLat = 31.2304 + radius * sin(simAngle)
        simLng = 121.4737 + radius * cos(simAngle) * 1.2
        val steps = when (engine.sport) {
            Sport.RIDE -> 0
            Sport.WALK, Sport.HIKE -> 2
            else -> 3
        }
        engine.onSimulatedStep(simLat, simLng, steps)
    }

    private fun maybeSpeak() {
        val state = engine.active ?: return
        if (!state.voiceEnabled || state.paused) return
        val km = (state.distanceM / 1000.0).toInt()
        if (km > lastAnnouncedKm && km > 0) {
            lastAnnouncedKm = km
            speak("已运动${km}公里，用时${Format.duration(state.durationSec)}")
        }
        if (!goalAnnounced && engine.goalReached()) {
            goalAnnounced = true
            speak("目标已完成")
        }
    }

    private fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_ADD, null, "yuedong")
    }

    private fun persistActive() {
        val state = engine.active ?: return
        val json = JSONObject()
            .put("clientId", state.clientId)
            .put("sportType", state.sportType)
            .put("startedAtMs", state.startedAtMs)
            .put("simulated", state.simulated)
            .put("goalType", state.goalType)
            .put("goalValue", state.goalValue)
            .put("voiceEnabled", state.voiceEnabled)
            .put("autoPause", state.autoPause)
            .put("paused", state.paused)
            .put("durationSec", state.durationSec)
            .put("pauseSec", state.pauseSec)
            .put("distanceM", state.distanceM)
            .put("steps", state.steps)
            .put("calories", state.calories)
            .put("elevationGainM", state.elevationGainM)
            .put("lastLat", state.lastLat ?: JSONObject.NULL)
            .put("lastLng", state.lastLng ?: JSONObject.NULL)
            .put("lastAlt", state.lastAlt ?: JSONObject.NULL)
        val points = JSONArray()
        state.points.forEach { p ->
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
        json.put("points", points)
        YuedongApp.instance.repo.prefs.saveActive(json.toString())
    }

    private fun restoreIfNeeded() {
        if (engine.running) return
        val raw = YuedongApp.instance.repo.prefs.loadActive() ?: return
        val json = JSONObject(raw)
        val active = ActiveWorkout(
            clientId = json.getString("clientId"),
            sportType = json.getString("sportType"),
            startedAtMs = json.getLong("startedAtMs"),
            simulated = json.optBoolean("simulated"),
            goalType = json.optString("goalType", "free"),
            goalValue = json.optDouble("goalValue", 0.0),
            voiceEnabled = json.optBoolean("voiceEnabled", true),
            autoPause = json.optBoolean("autoPause", true),
            paused = true,
            durationSec = json.optInt("durationSec"),
            pauseSec = json.optInt("pauseSec"),
            distanceM = json.optDouble("distanceM"),
            steps = json.optInt("steps"),
            calories = json.optInt("calories"),
            elevationGainM = json.optDouble("elevationGainM"),
            lastLat = if (json.isNull("lastLat")) null else json.optDouble("lastLat"),
            lastLng = if (json.isNull("lastLng")) null else json.optDouble("lastLng"),
            lastAlt = if (json.isNull("lastAlt")) null else json.optDouble("lastAlt")
        )
        val points = json.optJSONArray("points") ?: JSONArray()
        for (i in 0 until points.length()) {
            val p = points.getJSONObject(i)
            active.points += TrackPoint(
                seq = p.optInt("seq", i + 1),
                lat = p.optDouble("lat"),
                lng = p.optDouble("lng"),
                altitude = if (p.isNull("altitude")) null else p.optDouble("altitude"),
                accuracyM = if (p.isNull("accuracyM")) null else p.optDouble("accuracyM").toFloat(),
                recordedAt = p.optString("recordedAt"),
                speedMps = if (p.isNull("speedMps")) null else p.optDouble("speedMps").toFloat()
            )
        }
        engine.restore(active)
    }

    private fun updateTodaySteps(total: Float) {
        val prefs = YuedongApp.instance.repo.prefs
        val today = java.time.LocalDate.now().toString()
        if (prefs.stepBaselineDay != today || prefs.stepBaseline < 0) {
            prefs.stepBaselineDay = today
            prefs.stepBaseline = total.toLong()
        }
        val steps = (total.toLong() - prefs.stepBaseline).toInt().coerceAtLeast(0)
        prefs.todaySteps = steps
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "运动记录", NotificationManager.IMPORTANCE_LOW)
        )
    }

    private fun buildNotification(): Notification {
        val state = engine.active
        val text = if (state == null) "准备开始" else "${Format.duration(state.durationSec)} · ${Format.km(state.distanceM)} 公里"
        val intent = PendingIntent.getActivity(
            this, 0, Intent(this, LiveWorkoutActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle("跃动 · ${engine.sport.label}")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentIntent(intent)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFY_ID, buildNotification())
    }

    private fun stopSelfSafely() {
        handler.removeCallbacks(ticker)
        stopSensors()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        const val ACTION_START = "com.yuedong.app.START"
        const val ACTION_RESTORE = "com.yuedong.app.RESTORE"
        const val ACTION_STOP = "com.yuedong.app.STOP"
        const val EXTRA_SPORT = "sport"
        const val EXTRA_SIM = "sim"
        const val EXTRA_GOAL_TYPE = "goalType"
        const val EXTRA_GOAL_VALUE = "goalValue"
        const val EXTRA_VOICE = "voice"
        const val EXTRA_AUTO_PAUSE = "autoPause"
        private const val CHANNEL = "workout"
        private const val NOTIFY_ID = 21

        fun startIntent(context: Context, sport: String, simulated: Boolean, goalType: String, goalValue: Double, voice: Boolean, autoPause: Boolean): Intent {
            return Intent(context, WorkoutService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SPORT, sport)
                putExtra(EXTRA_SIM, simulated)
                putExtra(EXTRA_GOAL_TYPE, goalType)
                putExtra(EXTRA_GOAL_VALUE, goalValue)
                putExtra(EXTRA_VOICE, voice)
                putExtra(EXTRA_AUTO_PAUSE, autoPause)
            }
        }
    }
}
