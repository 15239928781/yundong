package com.yuedong.api;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class DeviceUsers {
    private final JdbcTemplate jdbc;

    public DeviceUsers(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long requireUserId(String deviceId) {
        if (deviceId == null || deviceId.isBlank()) {
            throw new ApiException(401, "缺少设备标识 X-Device-Id");
        }
        String id = deviceId.trim();
        if (id.length() > 64) {
            throw new ApiException(400, "设备标识过长");
        }
        Long existing = jdbc.query(
                "SELECT id FROM users WHERE device_id = ? AND deleted = 0",
                rs -> rs.next() ? rs.getLong(1) : null,
                id
        );
        if (existing != null) {
            return existing;
        }
        jdbc.update("INSERT INTO users (device_id, nickname) VALUES (?, ?)", id, "跃动用户");
        Long created = jdbc.queryForObject("SELECT id FROM users WHERE device_id = ?", Long.class, id);
        if (created == null) {
            throw new ApiException(500, "创建设备用户失败");
        }
        jdbc.update(
                "INSERT INTO profiles (user_id, nickname) VALUES (?, ?) ON DUPLICATE KEY UPDATE user_id = user_id",
                created, "跃动用户"
        );
        jdbc.update(
                "INSERT INTO goals (user_id) VALUES (?) ON DUPLICATE KEY UPDATE user_id = user_id",
                created
        );
        return created;
    }
}
