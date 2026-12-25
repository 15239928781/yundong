-- 跃动 · 示例数据（sample / demo）
-- 以下姓名、日期、步数和运动记录全部是演示用示例数据，不是真实用户数据。
-- 执行前请先运行 schema.sql。
-- 示例设备号：demo-sample-device

USE yuedong;

INSERT INTO users (id, device_id, nickname, created_at, updated_at, deleted)
VALUES (1, 'demo-sample-device', '林夏（示例）', '2026-11-19 08:00:00', '2026-12-25 09:41:00', 0)
ON DUPLICATE KEY UPDATE nickname = VALUES(nickname), deleted = 0;

INSERT INTO profiles (user_id, nickname, gender, birthday, height_cm, weight_kg, unit_system, updated_at)
VALUES (1, '林夏（示例）', 'female', '1996-05-18', 165.0, 54.0, 'metric', '2026-12-25 09:41:00')
ON DUPLICATE KEY UPDATE
  nickname = VALUES(nickname),
  gender = VALUES(gender),
  birthday = VALUES(birthday),
  height_cm = VALUES(height_cm),
  weight_kg = VALUES(weight_kg),
  unit_system = VALUES(unit_system);

INSERT INTO goals (
  user_id, daily_steps, weekly_distance_km, weekly_count, weekly_duration_min,
  reminder_enabled, reminder_days, reminder_time, sedentary_enabled, goal_notify_enabled, updated_at
) VALUES (
  1, 10000, 30.00, 4, 150,
  1, '1,3,5', '18:30', 0, 1, '2026-12-25 09:41:00'
)
ON DUPLICATE KEY UPDATE
  daily_steps = VALUES(daily_steps),
  weekly_distance_km = VALUES(weekly_distance_km),
  weekly_count = VALUES(weekly_count);

INSERT INTO daily_steps (user_id, day, steps) VALUES
  (1, '2026-12-25', 8426)
ON DUPLICATE KEY UPDATE steps = VALUES(steps);

-- 示例运动记录。sample_data = 1 表示示例数据。
INSERT INTO workouts (
  id, user_id, client_id, sport_type, started_at, ended_at,
  duration_sec, total_sec, pause_sec, distance_m, distance_estimated,
  avg_pace_sec, avg_speed_kmh, calories, steps, avg_cadence,
  avg_heart_rate, max_heart_rate, elevation_gain_m, location_name,
  feeling, note, simulated, sample_data
) VALUES
  (1, 1, 'sample-outdoor-run-20261225', 'outdoor_run',
   '2026-12-25 07:12:00', '2026-12-25 07:51:18',
   2322, 2358, 36, 6180.00, 0,
   376, 9.58, 412, 6540, 169,
   NULL, NULL, 48.0, '滨江公园（示例地点）',
   '感觉轻松', '沿江边跑了一圈，后半程状态不错。（示例备注）', 0, 1),
  (2, 1, 'sample-walk-20261224', 'walk',
   '2026-12-24 12:30:00', '2026-12-24 13:01:05',
   1865, 1865, 0, 2340.00, 0,
   797, 4.52, 126, 3120, 100,
   NULL, NULL, 8.0, '示例步行路线',
   NULL, NULL, 0, 1),
  (3, 1, 'sample-ride-20261223', 'ride',
   '2026-12-23 17:45:00', '2026-12-23 18:27:18',
   2538, 2538, 0, 12600.00, 0,
   NULL, 17.90, 338, NULL, NULL,
   NULL, NULL, 62.0, '示例骑行路线',
   NULL, NULL, 0, 1),
  (4, 1, 'sample-indoor-run-20261220', 'indoor_run',
   '2026-12-20 20:10:00', '2026-12-20 20:36:40',
   1590, 1590, 0, 4020.00, 1,
   396, 9.10, 281, 5280, 168,
   NULL, NULL, NULL, '室内（示例）',
   NULL, '室内跑步，距离为估算值。（示例）', 0, 1),
  (5, 1, 'sample-hike-20261219', 'hike',
   '2026-12-19 09:05:00', '2026-12-19 10:57:30',
   6750, 6750, 0, 7850.00, 0,
   860, 4.19, 520, 10240, 91,
   NULL, NULL, 186.0, '示例徒步路线',
   NULL, NULL, 0, 1)
ON DUPLICATE KEY UPDATE
  distance_m = VALUES(distance_m),
  sample_data = 1;

DELETE FROM workout_points WHERE workout_id IN (1, 2, 3, 5);
DELETE FROM workout_splits WHERE workout_id IN (1, 2, 3, 4, 5);

-- 示例轨迹：围绕示意坐标的闭合路线，不是真实 GPS 记录。
INSERT INTO workout_points (workout_id, seq, lat, lng, altitude, accuracy_m, recorded_at, speed_mps) VALUES
  (1, 1, 31.23040, 121.47370, 8.0, 6.0, '2026-12-25 07:12:00', 0.0),
  (1, 2, 31.23110, 121.47440, 9.0, 5.5, '2026-12-25 07:16:00', 2.6),
  (1, 3, 31.23200, 121.47560, 11.0, 5.0, '2026-12-25 07:21:00', 2.7),
  (1, 4, 31.23260, 121.47710, 12.0, 5.0, '2026-12-25 07:26:00', 2.8),
  (1, 5, 31.23220, 121.47840, 14.0, 6.0, '2026-12-25 07:31:00', 2.5),
  (1, 6, 31.23120, 121.47890, 13.0, 5.5, '2026-12-25 07:36:00', 2.6),
  (1, 7, 31.23020, 121.47810, 11.0, 5.0, '2026-12-25 07:41:00', 2.7),
  (1, 8, 31.22970, 121.47660, 10.0, 5.0, '2026-12-25 07:46:00', 2.6),
  (1, 9, 31.23010, 121.47480, 9.0, 5.5, '2026-12-25 07:50:00', 2.5),
  (1, 10, 31.23040, 121.47370, 8.0, 6.0, '2026-12-25 07:51:18', 0.4),
  (2, 1, 31.22880, 121.47020, 7.0, 8.0, '2026-12-24 12:30:00', 0.0),
  (2, 2, 31.22940, 121.47110, 7.5, 7.0, '2026-12-24 12:40:00', 1.3),
  (2, 3, 31.23000, 121.47200, 8.0, 7.0, '2026-12-24 12:50:00', 1.2),
  (2, 4, 31.22950, 121.47280, 7.5, 8.0, '2026-12-24 13:01:05', 1.1),
  (3, 1, 31.22000, 121.46000, 6.0, 6.0, '2026-12-23 17:45:00', 0.0),
  (3, 2, 31.22350, 121.46500, 8.0, 5.0, '2026-12-23 17:55:00', 5.0),
  (3, 3, 31.22800, 121.47100, 10.0, 5.0, '2026-12-23 18:08:00', 5.2),
  (3, 4, 31.23200, 121.47800, 9.0, 6.0, '2026-12-23 18:20:00', 4.8),
  (3, 5, 31.23450, 121.48300, 8.0, 6.0, '2026-12-23 18:27:18', 4.5),
  (5, 1, 31.20000, 121.44000, 20.0, 7.0, '2026-12-19 09:05:00', 0.0),
  (5, 2, 31.20300, 121.44400, 48.0, 6.0, '2026-12-19 09:30:00', 1.2),
  (5, 3, 31.20700, 121.44800, 92.0, 6.0, '2026-12-19 10:00:00', 1.1),
  (5, 4, 31.21000, 121.44600, 120.0, 7.0, '2026-12-19 10:30:00', 1.0),
  (5, 5, 31.20800, 121.44100, 70.0, 7.0, '2026-12-19 10:57:30', 1.0);

INSERT INTO workout_splits (workout_id, split_index, distance_m, duration_sec, pace_sec) VALUES
  (1, 1, 1000.00, 362, 362),
  (1, 2, 1000.00, 370, 370),
  (1, 3, 1000.00, 385, 385),
  (1, 4, 1000.00, 358, 358),
  (1, 5, 1000.00, 374, 374),
  (1, 6, 1000.00, 391, 391),
  (1, 7, 180.00, 68, 380),
  (2, 1, 1000.00, 790, 790),
  (2, 2, 1000.00, 805, 805),
  (2, 3, 340.00, 270, 794),
  (4, 1, 1000.00, 390, 390),
  (4, 2, 1000.00, 398, 398),
  (4, 3, 1000.00, 402, 402),
  (4, 4, 1000.00, 400, 400),
  (4, 5, 20.00, 8, 400);
