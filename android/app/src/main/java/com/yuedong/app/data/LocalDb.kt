package com.yuedong.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class LocalDb(context: Context) : SQLiteOpenHelper(context, "yuedong.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE workouts (
              client_id TEXT PRIMARY KEY,
              server_id INTEGER,
              sport_type TEXT NOT NULL,
              started_at TEXT NOT NULL,
              ended_at TEXT NOT NULL,
              duration_sec INTEGER NOT NULL,
              total_sec INTEGER NOT NULL,
              pause_sec INTEGER NOT NULL,
              distance_m REAL NOT NULL,
              distance_estimated INTEGER NOT NULL,
              avg_pace_sec INTEGER,
              avg_speed_kmh REAL,
              calories INTEGER,
              steps INTEGER,
              avg_cadence INTEGER,
              elevation_gain_m REAL,
              location_name TEXT,
              feeling TEXT,
              note TEXT,
              simulated INTEGER NOT NULL,
              sample_data INTEGER NOT NULL,
              synced INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE points (
              client_id TEXT NOT NULL,
              seq INTEGER NOT NULL,
              lat REAL NOT NULL,
              lng REAL NOT NULL,
              altitude REAL,
              accuracy_m REAL,
              recorded_at TEXT NOT NULL,
              speed_mps REAL,
              PRIMARY KEY (client_id, seq)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE splits (
              client_id TEXT NOT NULL,
              split_index INTEGER NOT NULL,
              distance_m REAL NOT NULL,
              duration_sec INTEGER NOT NULL,
              pace_sec INTEGER,
              PRIMARY KEY (client_id, split_index)
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun upsert(workout: Workout) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.insertWithOnConflict("workouts", null, workoutValues(workout), SQLiteDatabase.CONFLICT_REPLACE)
            db.delete("points", "client_id=?", arrayOf(workout.clientId))
            db.delete("splits", "client_id=?", arrayOf(workout.clientId))
            workout.points.forEach { p ->
                val cv = ContentValues().apply {
                    put("client_id", workout.clientId)
                    put("seq", p.seq)
                    put("lat", p.lat)
                    put("lng", p.lng)
                    put("altitude", p.altitude)
                    put("accuracy_m", p.accuracyM)
                    put("recorded_at", p.recordedAt)
                    put("speed_mps", p.speedMps)
                }
                db.insert("points", null, cv)
            }
            workout.splits.forEach { s ->
                val cv = ContentValues().apply {
                    put("client_id", workout.clientId)
                    put("split_index", s.index)
                    put("distance_m", s.distanceM)
                    put("duration_sec", s.durationSec)
                    put("pace_sec", s.paceSec)
                }
                db.insert("splits", null, cv)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun list(): List<Workout> {
        val result = mutableListOf<Workout>()
        readableDatabase.rawQuery("SELECT * FROM workouts ORDER BY started_at DESC", null).use { c ->
            while (c.moveToNext()) {
                result += readWorkout(c, withTrack = false)
            }
        }
        return result
    }

    fun get(clientId: String): Workout? {
        readableDatabase.rawQuery("SELECT * FROM workouts WHERE client_id=?", arrayOf(clientId)).use { c ->
            if (!c.moveToFirst()) return null
            return readWorkout(c, withTrack = true)
        }
    }

    fun unsynced(): List<Workout> = list().filter { !it.synced }.mapNotNull { get(it.clientId) }

    fun markSynced(clientId: String, serverId: Long?) {
        val cv = ContentValues().apply {
            put("synced", 1)
            if (serverId != null) put("server_id", serverId)
        }
        writableDatabase.update("workouts", cv, "client_id=?", arrayOf(clientId))
    }

    fun delete(clientId: String) {
        writableDatabase.delete("points", "client_id=?", arrayOf(clientId))
        writableDatabase.delete("splits", "client_id=?", arrayOf(clientId))
        writableDatabase.delete("workouts", "client_id=?", arrayOf(clientId))
    }

    fun deleteAll() {
        writableDatabase.delete("points", null, null)
        writableDatabase.delete("splits", null, null)
        writableDatabase.delete("workouts", null, null)
    }

    private fun workoutValues(w: Workout) = ContentValues().apply {
        put("client_id", w.clientId)
        put("server_id", w.serverId)
        put("sport_type", w.sportType)
        put("started_at", w.startedAt)
        put("ended_at", w.endedAt)
        put("duration_sec", w.durationSec)
        put("total_sec", w.totalSec)
        put("pause_sec", w.pauseSec)
        put("distance_m", w.distanceM)
        put("distance_estimated", if (w.distanceEstimated) 1 else 0)
        put("avg_pace_sec", w.avgPaceSec)
        put("avg_speed_kmh", w.avgSpeedKmh)
        put("calories", w.calories)
        put("steps", w.steps)
        put("avg_cadence", w.avgCadence)
        put("elevation_gain_m", w.elevationGainM)
        put("location_name", w.locationName)
        put("feeling", w.feeling)
        put("note", w.note)
        put("simulated", if (w.simulated) 1 else 0)
        put("sample_data", if (w.sampleData) 1 else 0)
        put("synced", if (w.synced) 1 else 0)
    }

    private fun readWorkout(c: android.database.Cursor, withTrack: Boolean): Workout {
        val clientId = c.getString(c.getColumnIndexOrThrow("client_id"))
        val workout = Workout(
            clientId = clientId,
            serverId = if (c.isNull(c.getColumnIndexOrThrow("server_id"))) null else c.getLong(c.getColumnIndexOrThrow("server_id")),
            sportType = c.getString(c.getColumnIndexOrThrow("sport_type")),
            startedAt = c.getString(c.getColumnIndexOrThrow("started_at")),
            endedAt = c.getString(c.getColumnIndexOrThrow("ended_at")),
            durationSec = c.getInt(c.getColumnIndexOrThrow("duration_sec")),
            totalSec = c.getInt(c.getColumnIndexOrThrow("total_sec")),
            pauseSec = c.getInt(c.getColumnIndexOrThrow("pause_sec")),
            distanceM = c.getDouble(c.getColumnIndexOrThrow("distance_m")),
            distanceEstimated = c.getInt(c.getColumnIndexOrThrow("distance_estimated")) == 1,
            avgPaceSec = c.intOrNull("avg_pace_sec"),
            avgSpeedKmh = c.doubleOrNull("avg_speed_kmh"),
            calories = c.intOrNull("calories"),
            steps = c.intOrNull("steps"),
            avgCadence = c.intOrNull("avg_cadence"),
            elevationGainM = c.doubleOrNull("elevation_gain_m"),
            locationName = c.stringOrNull("location_name"),
            feeling = c.stringOrNull("feeling"),
            note = c.stringOrNull("note"),
            simulated = c.getInt(c.getColumnIndexOrThrow("simulated")) == 1,
            sampleData = c.getInt(c.getColumnIndexOrThrow("sample_data")) == 1,
            synced = c.getInt(c.getColumnIndexOrThrow("synced")) == 1
        )
        if (withTrack) {
            readableDatabase.rawQuery(
                "SELECT * FROM points WHERE client_id=? ORDER BY seq",
                arrayOf(clientId)
            ).use { p ->
                while (p.moveToNext()) {
                    workout.points += TrackPoint(
                        seq = p.getInt(p.getColumnIndexOrThrow("seq")),
                        lat = p.getDouble(p.getColumnIndexOrThrow("lat")),
                        lng = p.getDouble(p.getColumnIndexOrThrow("lng")),
                        altitude = p.doubleOrNull("altitude"),
                        accuracyM = p.doubleOrNull("accuracy_m")?.toFloat(),
                        recordedAt = p.getString(p.getColumnIndexOrThrow("recorded_at")),
                        speedMps = p.doubleOrNull("speed_mps")?.toFloat()
                    )
                }
            }
            readableDatabase.rawQuery(
                "SELECT * FROM splits WHERE client_id=? ORDER BY split_index",
                arrayOf(clientId)
            ).use { s ->
                while (s.moveToNext()) {
                    workout.splits += Split(
                        index = s.getInt(s.getColumnIndexOrThrow("split_index")),
                        distanceM = s.getDouble(s.getColumnIndexOrThrow("distance_m")),
                        durationSec = s.getInt(s.getColumnIndexOrThrow("duration_sec")),
                        paceSec = s.intOrNull("pace_sec")
                    )
                }
            }
        }
        return workout
    }
}

private fun android.database.Cursor.intOrNull(name: String): Int? {
    val i = getColumnIndexOrThrow(name)
    return if (isNull(i)) null else getInt(i)
}

private fun android.database.Cursor.doubleOrNull(name: String): Double? {
    val i = getColumnIndexOrThrow(name)
    return if (isNull(i)) null else getDouble(i)
}

private fun android.database.Cursor.stringOrNull(name: String): String? {
    val i = getColumnIndexOrThrow(name)
    return if (isNull(i)) null else getString(i)
}
