-- 本地调试用账号。仅用于本机 MySQL，不要用于公网环境。
CREATE DATABASE IF NOT EXISTS yuedong
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'yuedong'@'localhost' IDENTIFIED BY 'yuedong_dev';
CREATE USER IF NOT EXISTS 'yuedong'@'%' IDENTIFIED BY 'yuedong_dev';
GRANT ALL PRIVILEGES ON yuedong.* TO 'yuedong'@'localhost';
GRANT ALL PRIVILEGES ON yuedong.* TO 'yuedong'@'%';
FLUSH PRIVILEGES;
