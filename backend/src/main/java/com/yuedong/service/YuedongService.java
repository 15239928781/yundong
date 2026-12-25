package com.yuedong.service;

import com.yuedong.api.ApiException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class YuedongService {
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Set<String> SPORT_TYPES = Set.of("outdoor_run", "indoor_run", "walk", "ride", "hike");

    private final JdbcTemplate jdbc;

    public YuedongService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Object> health() {
        Integer one = jdbc.queryForObject("SELECT 1", Integer.class);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", one != null && one == 1);
        body.put("service", "yuedong-server");
        body.put("database", "yuedong");
        body.put("time", LocalDateTime.now().format(DATE_TIME));
        return body;
    }

    public Map<String, Object> getProfile(long userId) {
        ensureProfile(userId);
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT nickname, gender, birthday, height_cm, weight_kg, unit_system FROM profiles WHERE user_id = ?",
                userId
        );
        Map<String, Object> totals = jdbc.queryForMap(
                """
                SELECT COALESCE(SUM(distance_m),0) AS distance_m,
                       COUNT(*) AS workout_count,
                       COALESCE(SUM(duration_sec),0) AS duration_sec
                FROM workouts WHERE user_id = ?
                """,
                userId
        );
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", true);
        body.put("nickname", row.get("nickname"));
        body.put("gender", row.get("gender"));
        body.put("birthday", row.get("birthday") == null ? null : row.get("birthday").toString());
        body.put("heightCm", row.get("height_cm"));
        body.put("weightKg", row.get("weight_kg"));
        body.put("unitSystem", row.get("unit_system"));
        body.put("totalDistanceM", totals.get("distance_m"));
        body.put("workoutCount", totals.get("workout_count"));
        body.put("totalDurationSec", totals.get("duration_sec"));
        return body;
    }

    @Transactional
    public Map<String, Object> updateProfile(long userId, Map<String, Object> body) {
        ensureProfile(userId);
        String nickname = str(body.get("nickname"), "跃动用户");
        String gender = str(body.get("gender"), "unknown");
        String birthday = blankToNull(str(body.get("birthday"), null));
        Double height = num(body.get("heightCm"));
        Double weight = num(body.get("weightKg"));
        String unit = str(body.get("unitSystem"), "metric");
        if (!unit.equals("metric") && !unit.equals("imperial")) {
            throw new ApiException(400, "单位只能是 metric 或 imperial");
        }
        jdbc.update(
                """
                UPDATE profiles
                SET nickname = ?, gender = ?, birthday = ?, height_cm = ?, weight_kg = ?, unit_system = ?
                WHERE user_id = ?
                """,
                nickname, gender, birthday, height, weight, unit, userId
        );
        jdbc.update("UPDATE users SET nickname = ? WHERE id = ?", nickname, userId);
        return getProfile(userId);
    }

    public Map<String, Object> getGoals(long userId) {
        ensureGoals(userId);
        Map<String, Object> row = jdbc.queryForMap("SELECT * FROM goals WHERE user_id = ?", userId);
        Map<String, Object> body = goalMap(row);
        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        Map<String, Object> week = jdbc.queryForMap(
                """
                SELECT COALESCE(SUM(distance_m),0) AS distance_m, COUNT(*) AS workout_count,
                       COALESCE(SUM(duration_sec),0) AS duration_sec
                FROM workouts
                WHERE user_id = ? AND started_at >= ? AND started_at < ?
                """,
                userId,
                Timestamp.valueOf(weekStart.atStartOfDay()),
                Timestamp.valueOf(weekStart.plusDays(7).atStartOfDay())
        );
        Integer todaySteps = jdbc.query(
                "SELECT steps FROM daily_steps WHERE user_id = ? AND day = ?",
                rs -> rs.next() ? rs.getInt(1) : 0,
                userId, Date.valueOf(today)
        );
        body.put("todaySteps", todaySteps == null ? 0 : todaySteps);
        body.put("weekDistanceM", week.get("distance_m"));
        body.put("weekCount", week.get("workout_count"));
        body.put("weekDurationSec", week.get("duration_sec"));
        return body;
    }

    @Transactional
    public Map<String, Object> updateGoals(long userId, Map<String, Object> body) {
        ensureGoals(userId);
        int dailySteps = intVal(body.get("dailySteps"), 10000);
        double weeklyDistance = num(body.get("weeklyDistanceKm")) == null ? 30.0 : num(body.get("weeklyDistanceKm"));
        int weeklyCount = intVal(body.get("weeklyCount"), 4);
        int weeklyDuration = intVal(body.get("weeklyDurationMin"), 150);
        boolean reminderEnabled = bool(body.get("reminderEnabled"), false);
        String reminderDays = str(body.get("reminderDays"), "1,3,5");
        String reminderTime = str(body.get("reminderTime"), "18:30");
        boolean sedentary = bool(body.get("sedentaryEnabled"), false);
        boolean goalNotify = bool(body.get("goalNotifyEnabled"), true);
        if (dailySteps < 1000 || dailySteps > 50000) {
            throw new ApiException(400, "每日步数目标需在 1000 到 50000 之间");
        }
        jdbc.update(
                """
                UPDATE goals SET daily_steps=?, weekly_distance_km=?, weekly_count=?, weekly_duration_min=?,
                  reminder_enabled=?, reminder_days=?, reminder_time=?, sedentary_enabled=?, goal_notify_enabled=?
                WHERE user_id=?
                """,
                dailySteps, weeklyDistance, weeklyCount, weeklyDuration,
                reminderEnabled ? 1 : 0, reminderDays, reminderTime, sedentary ? 1 : 0, goalNotify ? 1 : 0,
                userId
        );
        return getGoals(userId);
    }

    public List<Map<String, Object>> listWorkouts(long userId, String type) {
        String sql = "SELECT * FROM workouts WHERE user_id = ?";
        List<Object> args = new ArrayList<>();
        args.add(userId);
        if (type != null && !type.isBlank() && !"all".equals(type)) {
            if ("run".equals(type)) {
                sql += " AND sport_type IN ('outdoor_run','indoor_run')";
            } else {
                sql += " AND sport_type = ?";
                args.add(type);
            }
        }
        sql += " ORDER BY started_at DESC";
        return jdbc.query(sql, (rs, i) -> workoutSummary(rs), args.toArray());
    }

    public Map<String, Object> getWorkout(long userId, String id) {
        Map<String, Object> workout = findWorkout(userId, id);
        long workoutId = ((Number) workout.get("id")).longValue();
        workout.put("points", jdbc.query(
                "SELECT seq, lat, lng, altitude, accuracy_m, recorded_at, speed_mps FROM workout_points WHERE workout_id = ? ORDER BY seq",
                (rs, i) -> {
                    Map<String, Object> p = new LinkedHashMap<>();
                    p.put("seq", rs.getInt("seq"));
                    p.put("lat", rs.getDouble("lat"));
                    p.put("lng", rs.getDouble("lng"));
                    p.put("altitude", rs.getObject("altitude"));
                    p.put("accuracyM", rs.getObject("accuracy_m"));
                    p.put("recordedAt", formatTs(rs.getTimestamp("recorded_at")));
                    p.put("speedMps", rs.getObject("speed_mps"));
                    return p;
                },
                workoutId
        ));
        workout.put("splits", jdbc.query(
                "SELECT split_index, distance_m, duration_sec, pace_sec FROM workout_splits WHERE workout_id = ? ORDER BY split_index",
                (rs, i) -> {
                    Map<String, Object> s = new LinkedHashMap<>();
                    s.put("index", rs.getInt("split_index"));
                    s.put("distanceM", rs.getBigDecimal("distance_m"));
                    s.put("durationSec", rs.getInt("duration_sec"));
                    s.put("paceSec", rs.getObject("pace_sec"));
                    return s;
                },
                workoutId
        ));
        workout.put("ok", true);
        return workout;
    }

    @Transactional
    public Map<String, Object> upsertWorkout(long userId, Map<String, Object> body) {
        String clientId = str(body.get("clientId"), null);
        if (clientId == null || clientId.isBlank()) {
            throw new ApiException(400, "缺少 clientId");
        }
        String sportType = str(body.get("sportType"), null);
        if (sportType == null || !SPORT_TYPES.contains(sportType)) {
            throw new ApiException(400, "运动类型无效");
        }
        LocalDateTime started = parseDateTime(str(body.get("startedAt"), null), "开始时间");
        LocalDateTime ended = parseDateTime(str(body.get("endedAt"), null), "结束时间");
        Long existingId = jdbc.query(
                "SELECT id FROM workouts WHERE user_id = ? AND client_id = ?",
                rs -> rs.next() ? rs.getLong(1) : null,
                userId, clientId
        );
        long workoutId;
        if (existingId == null) {
            KeyHolder keys = new GeneratedKeyHolder();
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement(
                        """
                        INSERT INTO workouts (
                          user_id, client_id, sport_type, started_at, ended_at, duration_sec, total_sec, pause_sec,
                          distance_m, distance_estimated, avg_pace_sec, avg_speed_kmh, calories, steps, avg_cadence,
                          avg_heart_rate, max_heart_rate, elevation_gain_m, location_name, feeling, note, simulated, sample_data
                        ) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                        """,
                        Statement.RETURN_GENERATED_KEYS
                );
                bindWorkout(ps, userId, clientId, sportType, started, ended, body);
                return ps;
            }, keys);
            Number key = keys.getKey();
            if (key == null) {
                throw new ApiException(500, "保存运动记录失败");
            }
            workoutId = key.longValue();
        } else {
            workoutId = existingId;
            jdbc.update(
                    """
                    UPDATE workouts SET sport_type=?, started_at=?, ended_at=?, duration_sec=?, total_sec=?, pause_sec=?,
                      distance_m=?, distance_estimated=?, avg_pace_sec=?, avg_speed_kmh=?, calories=?, steps=?, avg_cadence=?,
                      avg_heart_rate=?, max_heart_rate=?, elevation_gain_m=?, location_name=?, feeling=?, note=?, simulated=?
                    WHERE id=?
                    """,
                    sportType,
                    Timestamp.valueOf(started),
                    Timestamp.valueOf(ended),
                    intVal(body.get("durationSec"), 0),
                    intVal(body.get("totalSec"), 0),
                    intVal(body.get("pauseSec"), 0),
                    num(body.get("distanceM")) == null ? 0 : num(body.get("distanceM")),
                    bool(body.get("distanceEstimated"), false) ? 1 : 0,
                    intOrNull(body.get("avgPaceSec")),
                    num(body.get("avgSpeedKmh")),
                    intOrNull(body.get("calories")),
                    intOrNull(body.get("steps")),
                    intOrNull(body.get("avgCadence")),
                    intOrNull(body.get("avgHeartRate")),
                    intOrNull(body.get("maxHeartRate")),
                    num(body.get("elevationGainM")),
                    blankToNull(str(body.get("locationName"), null)),
                    blankToNull(str(body.get("feeling"), null)),
                    blankToNull(str(body.get("note"), null)),
                    bool(body.get("simulated"), false) ? 1 : 0,
                    workoutId
            );
            jdbc.update("DELETE FROM workout_points WHERE workout_id = ?", workoutId);
            jdbc.update("DELETE FROM workout_splits WHERE workout_id = ?", workoutId);
        }
        insertPoints(workoutId, body.get("points"));
        insertSplits(workoutId, body.get("splits"));
        return getWorkout(userId, String.valueOf(workoutId));
    }

    @Transactional
    public void deleteWorkout(long userId, String id) {
        Map<String, Object> workout = findWorkout(userId, id);
        long workoutId = ((Number) workout.get("id")).longValue();
        jdbc.update("DELETE FROM workout_points WHERE workout_id = ?", workoutId);
        jdbc.update("DELETE FROM workout_splits WHERE workout_id = ?", workoutId);
        jdbc.update("DELETE FROM workouts WHERE id = ? AND user_id = ?", workoutId, userId);
    }

    public Map<String, Object> stats(long userId, String period, String type, String anchor) {
        LocalDate anchorDate = anchor == null || anchor.isBlank() ? LocalDate.now() : LocalDate.parse(anchor);
        LocalDate start;
        LocalDate end;
        switch (period) {
            case "month" -> {
                start = anchorDate.withDayOfMonth(1);
                end = start.plusMonths(1);
            }
            case "year" -> {
                start = anchorDate.withDayOfYear(1);
                end = start.plusYears(1);
            }
            case "all" -> {
                start = LocalDate.of(2000, 1, 1);
                end = LocalDate.now().plusDays(1);
            }
            default -> {
                period = "week";
                start = anchorDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                end = start.plusDays(7);
            }
        }
        String typeFilter = "";
        List<Object> args = new ArrayList<>();
        args.add(userId);
        args.add(Timestamp.valueOf(start.atStartOfDay()));
        args.add(Timestamp.valueOf(end.atStartOfDay()));
        if (type != null && !type.isBlank() && !"all".equals(type)) {
            if ("run".equals(type)) {
                typeFilter = " AND sport_type IN ('outdoor_run','indoor_run')";
            } else {
                typeFilter = " AND sport_type = ?";
                args.add(type);
            }
        }
        Map<String, Object> totals = jdbc.queryForMap(
                "SELECT COALESCE(SUM(distance_m),0) AS distance_m, COUNT(*) AS workout_count, "
                        + "COALESCE(SUM(duration_sec),0) AS duration_sec, COALESCE(SUM(calories),0) AS calories "
                        + "FROM workouts WHERE user_id = ? AND started_at >= ? AND started_at < ?" + typeFilter,
                args.toArray()
        );
        List<Map<String, Object>> buckets = jdbc.query(
                "SELECT DATE(started_at) AS day, COALESCE(SUM(distance_m),0) AS distance_m "
                        + "FROM workouts WHERE user_id = ? AND started_at >= ? AND started_at < ?" + typeFilter
                        + " GROUP BY DATE(started_at) ORDER BY day",
                (rs, i) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("day", rs.getDate("day").toString());
                    row.put("distanceM", rs.getBigDecimal("distance_m"));
                    return row;
                },
                args.toArray()
        );
        List<Object> typeArgs = new ArrayList<>();
        typeArgs.add(userId);
        typeArgs.add(Timestamp.valueOf(start.atStartOfDay()));
        typeArgs.add(Timestamp.valueOf(end.atStartOfDay()));
        List<Map<String, Object>> distribution = jdbc.query(
                """
                SELECT sport_type, COALESCE(SUM(distance_m),0) AS distance_m, COUNT(*) AS workout_count
                FROM workouts
                WHERE user_id = ? AND started_at >= ? AND started_at < ?
                GROUP BY sport_type
                """,
                (rs, i) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("sportType", rs.getString("sport_type"));
                    row.put("distanceM", rs.getBigDecimal("distance_m"));
                    row.put("workoutCount", rs.getInt("workout_count"));
                    return row;
                },
                typeArgs.toArray()
        );
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", true);
        body.put("period", period);
        body.put("start", start.toString());
        body.put("end", end.minusDays(1).toString());
        body.put("distanceM", totals.get("distance_m"));
        body.put("workoutCount", totals.get("workout_count"));
        body.put("durationSec", totals.get("duration_sec"));
        body.put("calories", totals.get("calories"));
        body.put("buckets", buckets);
        body.put("distribution", distribution);
        body.put("bests", bests(userId));
        return body;
    }

    @Transactional
    public Map<String, Object> saveSteps(long userId, Map<String, Object> body) {
        String day = str(body.get("day"), LocalDate.now().toString());
        int steps = intVal(body.get("steps"), 0);
        jdbc.update(
                """
                INSERT INTO daily_steps (user_id, day, steps) VALUES (?, ?, ?)
                ON DUPLICATE KEY UPDATE steps = VALUES(steps)
                """,
                userId, Date.valueOf(day), Math.max(steps, 0)
        );
        return Map.of("ok", true, "day", day, "steps", Math.max(steps, 0));
    }

    public Map<String, Object> snapshot(long userId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", true);
        body.put("profile", getProfile(userId));
        body.put("goals", getGoals(userId));
        List<Map<String, Object>> workouts = new ArrayList<>();
        for (Map<String, Object> item : listWorkouts(userId, "all")) {
            workouts.add(getWorkout(userId, String.valueOf(item.get("id"))));
        }
        body.put("workouts", workouts);
        return body;
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> sync(long userId, Map<String, Object> body) {
        if (body.get("profile") instanceof Map<?, ?> profile) {
            updateProfile(userId, (Map<String, Object>) profile);
        }
        if (body.get("goals") instanceof Map<?, ?> goals) {
            updateGoals(userId, (Map<String, Object>) goals);
        }
        if (body.get("steps") instanceof Map<?, ?> steps) {
            saveSteps(userId, (Map<String, Object>) steps);
        }
        if (body.get("workouts") instanceof List<?> workouts) {
            for (Object item : workouts) {
                if (item instanceof Map<?, ?> workout) {
                    upsertWorkout(userId, (Map<String, Object>) workout);
                }
            }
        }
        if (body.get("deletedClientIds") instanceof List<?> deleted) {
            for (Object id : deleted) {
                if (id != null) {
                    jdbc.update("DELETE FROM workouts WHERE user_id = ? AND client_id = ?", userId, id.toString());
                }
            }
        }
        return snapshot(userId);
    }

    @Transactional
    public void deleteWorkoutData(long userId) {
        List<Long> ids = jdbc.query("SELECT id FROM workouts WHERE user_id = ?", (rs, i) -> rs.getLong(1), userId);
        for (Long id : ids) {
            jdbc.update("DELETE FROM workout_points WHERE workout_id = ?", id);
            jdbc.update("DELETE FROM workout_splits WHERE workout_id = ?", id);
        }
        jdbc.update("DELETE FROM workouts WHERE user_id = ?", userId);
        jdbc.update("DELETE FROM daily_steps WHERE user_id = ?", userId);
    }

    @Transactional
    public void deleteAccount(long userId, String deviceId) {
        deleteWorkoutData(userId);
        jdbc.update("DELETE FROM goals WHERE user_id = ?", userId);
        jdbc.update("DELETE FROM profiles WHERE user_id = ?", userId);
        jdbc.update("UPDATE users SET deleted = 1, device_id = ? WHERE id = ?", deviceId + "#deleted#" + userId, userId);
    }

    private Map<String, Object> bests(long userId) {
        Map<String, Object> bests = new LinkedHashMap<>();
        Double farthest = jdbc.query(
                "SELECT MAX(distance_m) FROM workouts WHERE user_id = ?",
                rs -> rs.next() ? rs.getDouble(1) : null,
                userId
        );
        Integer fastestPace = jdbc.query(
                "SELECT MIN(avg_pace_sec) FROM workouts WHERE user_id = ? AND sport_type IN ('outdoor_run','indoor_run') AND avg_pace_sec IS NOT NULL AND distance_m >= 1000",
                rs -> rs.next() ? (Integer) rs.getObject(1) : null,
                userId
        );
        Integer best5k = jdbc.query(
                """
                SELECT MIN(duration_sec) FROM workouts
                WHERE user_id = ? AND sport_type IN ('outdoor_run','indoor_run') AND distance_m >= 5000
                """,
                rs -> rs.next() ? (Integer) rs.getObject(1) : null,
                userId
        );
        bests.put("farthestDistanceM", farthest);
        bests.put("fastestPaceSec", fastestPace);
        bests.put("best5kSec", best5k);
        return bests;
    }

    private Map<String, Object> findWorkout(long userId, String id) {
        List<Map<String, Object>> rows;
        if (id.chars().allMatch(Character::isDigit)) {
            rows = jdbc.query(
                    "SELECT * FROM workouts WHERE user_id = ? AND id = ?",
                    (rs, i) -> workoutSummary(rs),
                    userId, Long.parseLong(id)
            );
        } else {
            rows = jdbc.query(
                    "SELECT * FROM workouts WHERE user_id = ? AND client_id = ?",
                    (rs, i) -> workoutSummary(rs),
                    userId, id
            );
        }
        if (rows.isEmpty()) {
            throw new ApiException(404, "找不到这条运动记录");
        }
        return rows.get(0);
    }

    private Map<String, Object> workoutSummary(java.sql.ResultSet rs) throws java.sql.SQLException {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", rs.getLong("id"));
        row.put("clientId", rs.getString("client_id"));
        row.put("sportType", rs.getString("sport_type"));
        row.put("startedAt", formatTs(rs.getTimestamp("started_at")));
        row.put("endedAt", formatTs(rs.getTimestamp("ended_at")));
        row.put("durationSec", rs.getInt("duration_sec"));
        row.put("totalSec", rs.getInt("total_sec"));
        row.put("pauseSec", rs.getInt("pause_sec"));
        row.put("distanceM", rs.getBigDecimal("distance_m"));
        row.put("distanceEstimated", rs.getInt("distance_estimated") == 1);
        row.put("avgPaceSec", rs.getObject("avg_pace_sec"));
        row.put("avgSpeedKmh", rs.getBigDecimal("avg_speed_kmh"));
        row.put("calories", rs.getObject("calories"));
        row.put("steps", rs.getObject("steps"));
        row.put("avgCadence", rs.getObject("avg_cadence"));
        row.put("avgHeartRate", rs.getObject("avg_heart_rate"));
        row.put("maxHeartRate", rs.getObject("max_heart_rate"));
        row.put("elevationGainM", rs.getBigDecimal("elevation_gain_m"));
        row.put("locationName", rs.getString("location_name"));
        row.put("feeling", rs.getString("feeling"));
        row.put("note", rs.getString("note"));
        row.put("simulated", rs.getInt("simulated") == 1);
        row.put("sampleData", rs.getInt("sample_data") == 1);
        return row;
    }

    private void bindWorkout(
            PreparedStatement ps, long userId, String clientId, String sportType,
            LocalDateTime started, LocalDateTime ended, Map<String, Object> body
    ) throws java.sql.SQLException {
        ps.setLong(1, userId);
        ps.setString(2, clientId);
        ps.setString(3, sportType);
        ps.setTimestamp(4, Timestamp.valueOf(started));
        ps.setTimestamp(5, Timestamp.valueOf(ended));
        ps.setInt(6, intVal(body.get("durationSec"), 0));
        ps.setInt(7, intVal(body.get("totalSec"), 0));
        ps.setInt(8, intVal(body.get("pauseSec"), 0));
        ps.setBigDecimal(9, BigDecimal.valueOf(num(body.get("distanceM")) == null ? 0 : num(body.get("distanceM"))));
        ps.setInt(10, bool(body.get("distanceEstimated"), false) ? 1 : 0);
        setInt(ps, 11, intOrNull(body.get("avgPaceSec")));
        setDouble(ps, 12, num(body.get("avgSpeedKmh")));
        setInt(ps, 13, intOrNull(body.get("calories")));
        setInt(ps, 14, intOrNull(body.get("steps")));
        setInt(ps, 15, intOrNull(body.get("avgCadence")));
        setInt(ps, 16, intOrNull(body.get("avgHeartRate")));
        setInt(ps, 17, intOrNull(body.get("maxHeartRate")));
        setDouble(ps, 18, num(body.get("elevationGainM")));
        ps.setString(19, blankToNull(str(body.get("locationName"), null)));
        ps.setString(20, blankToNull(str(body.get("feeling"), null)));
        ps.setString(21, blankToNull(str(body.get("note"), null)));
        ps.setInt(22, bool(body.get("simulated"), false) ? 1 : 0);
        ps.setInt(23, 0);
    }

    @SuppressWarnings("unchecked")
    private void insertPoints(long workoutId, Object raw) {
        if (!(raw instanceof List<?> points)) {
            return;
        }
        int seq = 1;
        for (Object item : points) {
            if (!(item instanceof Map<?, ?> point)) {
                continue;
            }
            Map<String, Object> p = (Map<String, Object>) point;
            Double lat = num(p.get("lat"));
            Double lng = num(p.get("lng"));
            if (lat == null || lng == null) {
                continue;
            }
            String recorded = str(p.get("recordedAt"), LocalDateTime.now().format(DATE_TIME));
            jdbc.update(
                    """
                    INSERT INTO workout_points (workout_id, seq, lat, lng, altitude, accuracy_m, recorded_at, speed_mps)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    workoutId,
                    intVal(p.get("seq"), seq),
                    lat,
                    lng,
                    num(p.get("altitude")),
                    num(p.get("accuracyM")),
                    Timestamp.valueOf(parseDateTime(recorded, "轨迹时间")),
                    num(p.get("speedMps"))
            );
            seq++;
        }
    }

    @SuppressWarnings("unchecked")
    private void insertSplits(long workoutId, Object raw) {
        if (!(raw instanceof List<?> splits)) {
            return;
        }
        for (Object item : splits) {
            if (!(item instanceof Map<?, ?> split)) {
                continue;
            }
            Map<String, Object> s = (Map<String, Object>) split;
            jdbc.update(
                    "INSERT INTO workout_splits (workout_id, split_index, distance_m, duration_sec, pace_sec) VALUES (?, ?, ?, ?, ?)",
                    workoutId,
                    intVal(s.get("index"), 1),
                    num(s.get("distanceM")) == null ? 0 : num(s.get("distanceM")),
                    intVal(s.get("durationSec"), 0),
                    intOrNull(s.get("paceSec"))
            );
        }
    }

    private Map<String, Object> goalMap(Map<String, Object> row) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", true);
        body.put("dailySteps", row.get("daily_steps"));
        body.put("weeklyDistanceKm", row.get("weekly_distance_km"));
        body.put("weeklyCount", row.get("weekly_count"));
        body.put("weeklyDurationMin", row.get("weekly_duration_min"));
        body.put("reminderEnabled", toBool(row.get("reminder_enabled")));
        body.put("reminderDays", row.get("reminder_days"));
        body.put("reminderTime", row.get("reminder_time"));
        body.put("sedentaryEnabled", toBool(row.get("sedentary_enabled")));
        body.put("goalNotifyEnabled", toBool(row.get("goal_notify_enabled")));
        return body;
    }

    private void ensureProfile(long userId) {
        jdbc.update(
                "INSERT INTO profiles (user_id, nickname) VALUES (?, ?) ON DUPLICATE KEY UPDATE user_id = user_id",
                userId, "跃动用户"
        );
    }

    private void ensureGoals(long userId) {
        jdbc.update("INSERT INTO goals (user_id) VALUES (?) ON DUPLICATE KEY UPDATE user_id = user_id", userId);
    }

    private static String formatTs(Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime().format(DATE_TIME);
    }

    private static LocalDateTime parseDateTime(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new ApiException(400, label + "不能为空");
        }
        String normalized = value.trim().replace('T', ' ');
        if (normalized.length() == 16) {
            normalized = normalized + ":00";
        }
        if (normalized.length() > 19) {
            normalized = normalized.substring(0, 19);
        }
        try {
            return LocalDateTime.parse(normalized, DATE_TIME);
        } catch (Exception ex) {
            throw new ApiException(400, label + "格式无效");
        }
    }

    private static String str(Object value, String fallback) {
        if (value == null) {
            return fallback;
        }
        String text = value.toString().trim();
        return text.isEmpty() ? fallback : text;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static Double num(Object value) {
        if (value == null || value.toString().isBlank()) {
            return null;
        }
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        return Double.parseDouble(value.toString());
    }

    private static Integer intOrNull(Object value) {
        if (value == null || value.toString().isBlank()) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        return Integer.parseInt(value.toString());
    }

    private static int intVal(Object value, int fallback) {
        Integer parsed = intOrNull(value);
        return parsed == null ? fallback : parsed;
    }

    private static boolean bool(Object value, boolean fallback) {
        if (value == null) {
            return fallback;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        String text = value.toString();
        return "true".equalsIgnoreCase(text) || "1".equals(text);
    }

    private static boolean toBool(Object value) {
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof Number n) {
            return n.intValue() != 0;
        }
        return bool(value, false);
    }

    private static void setInt(PreparedStatement ps, int index, Integer value) throws java.sql.SQLException {
        if (value == null) {
            ps.setObject(index, null);
        } else {
            ps.setInt(index, value);
        }
    }

    private static void setDouble(PreparedStatement ps, int index, Double value) throws java.sql.SQLException {
        if (value == null) {
            ps.setObject(index, null);
        } else {
            ps.setDouble(index, value);
        }
    }
}
