-- 跃动 · MySQL 库表结构
-- 数据库名：yuedong
-- 字符集：utf8mb4
-- 说明：本文件只建表，不含业务数据。示例数据见 seed.sql。

CREATE DATABASE IF NOT EXISTS yuedong
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_unicode_ci;

USE yuedong;

CREATE TABLE IF NOT EXISTS users (
  id            BIGINT PRIMARY KEY AUTO_INCREMENT,
  device_id     VARCHAR(64)  NOT NULL,
  nickname      VARCHAR(64)  NOT NULL DEFAULT '跃动用户',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted       TINYINT      NOT NULL DEFAULT 0,
  UNIQUE KEY uk_users_device (device_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS profiles (
  user_id       BIGINT PRIMARY KEY,
  nickname      VARCHAR(64)  NOT NULL DEFAULT '跃动用户',
  gender        VARCHAR(16)  NOT NULL DEFAULT 'unknown',
  birthday      DATE         NULL,
  height_cm     DECIMAL(5,1) NULL,
  weight_kg     DECIMAL(5,1) NULL,
  unit_system   VARCHAR(16)  NOT NULL DEFAULT 'metric',
  updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_profiles_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS goals (
  user_id               BIGINT PRIMARY KEY,
  daily_steps           INT           NOT NULL DEFAULT 10000,
  weekly_distance_km    DECIMAL(8,2)  NOT NULL DEFAULT 30.00,
  weekly_count          INT           NOT NULL DEFAULT 4,
  weekly_duration_min   INT           NOT NULL DEFAULT 150,
  reminder_enabled      TINYINT       NOT NULL DEFAULT 0,
  reminder_days         VARCHAR(32)   NOT NULL DEFAULT '1,3,5',
  reminder_time         VARCHAR(8)    NOT NULL DEFAULT '18:30',
  sedentary_enabled     TINYINT       NOT NULL DEFAULT 0,
  goal_notify_enabled   TINYINT       NOT NULL DEFAULT 1,
  updated_at            DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_goals_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS workouts (
  id                  BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id             BIGINT        NOT NULL,
  client_id           VARCHAR(64)   NOT NULL,
  sport_type          VARCHAR(32)   NOT NULL,
  started_at          DATETIME      NOT NULL,
  ended_at            DATETIME      NOT NULL,
  duration_sec        INT           NOT NULL,
  total_sec           INT           NOT NULL,
  pause_sec           INT           NOT NULL DEFAULT 0,
  distance_m          DECIMAL(10,2) NOT NULL DEFAULT 0,
  distance_estimated  TINYINT       NOT NULL DEFAULT 0,
  avg_pace_sec        INT           NULL,
  avg_speed_kmh       DECIMAL(6,2)  NULL,
  calories            INT           NULL,
  steps               INT           NULL,
  avg_cadence         INT           NULL,
  avg_heart_rate      INT           NULL,
  max_heart_rate      INT           NULL,
  elevation_gain_m    DECIMAL(8,1)  NULL,
  location_name       VARCHAR(128)  NULL,
  feeling             VARCHAR(64)   NULL,
  note                VARCHAR(500)  NULL,
  simulated           TINYINT       NOT NULL DEFAULT 0,
  sample_data         TINYINT       NOT NULL DEFAULT 0,
  created_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_workouts_client (user_id, client_id),
  KEY idx_workouts_user_time (user_id, started_at),
  CONSTRAINT fk_workouts_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS workout_points (
  id            BIGINT PRIMARY KEY AUTO_INCREMENT,
  workout_id    BIGINT   NOT NULL,
  seq           INT      NOT NULL,
  lat           DOUBLE   NOT NULL,
  lng           DOUBLE   NOT NULL,
  altitude      DOUBLE   NULL,
  accuracy_m    FLOAT    NULL,
  recorded_at   DATETIME NOT NULL,
  speed_mps     FLOAT    NULL,
  KEY idx_points_workout (workout_id, seq),
  CONSTRAINT fk_points_workout FOREIGN KEY (workout_id) REFERENCES workouts(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS workout_splits (
  id            BIGINT PRIMARY KEY AUTO_INCREMENT,
  workout_id    BIGINT        NOT NULL,
  split_index   INT           NOT NULL,
  distance_m    DECIMAL(10,2) NOT NULL,
  duration_sec  INT           NOT NULL,
  pace_sec      INT           NULL,
  KEY idx_splits_workout (workout_id, split_index),
  CONSTRAINT fk_splits_workout FOREIGN KEY (workout_id) REFERENCES workouts(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS daily_steps (
  user_id     BIGINT NOT NULL,
  day         DATE   NOT NULL,
  steps       INT    NOT NULL DEFAULT 0,
  updated_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id, day),
  CONSTRAINT fk_steps_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
