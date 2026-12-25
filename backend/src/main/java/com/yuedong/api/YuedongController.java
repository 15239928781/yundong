package com.yuedong.api;

import com.yuedong.service.YuedongService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class YuedongController {
    private final DeviceUsers devices;
    private final YuedongService service;

    public YuedongController(DeviceUsers devices, YuedongService service) {
        this.devices = devices;
        this.service = service;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return service.health();
    }

    @GetMapping("/profile")
    public Map<String, Object> profile(@RequestHeader("X-Device-Id") String deviceId) {
        return service.getProfile(devices.requireUserId(deviceId));
    }

    @PutMapping("/profile")
    public Map<String, Object> updateProfile(
            @RequestHeader("X-Device-Id") String deviceId,
            @RequestBody Map<String, Object> body
    ) {
        return service.updateProfile(devices.requireUserId(deviceId), body);
    }

    @GetMapping("/goals")
    public Map<String, Object> goals(@RequestHeader("X-Device-Id") String deviceId) {
        return service.getGoals(devices.requireUserId(deviceId));
    }

    @PutMapping("/goals")
    public Map<String, Object> updateGoals(
            @RequestHeader("X-Device-Id") String deviceId,
            @RequestBody Map<String, Object> body
    ) {
        return service.updateGoals(devices.requireUserId(deviceId), body);
    }

    @GetMapping("/workouts")
    public Map<String, Object> workouts(
            @RequestHeader("X-Device-Id") String deviceId,
            @RequestParam(value = "type", required = false) String type
    ) {
        List<Map<String, Object>> items = service.listWorkouts(devices.requireUserId(deviceId), type);
        return Map.of("ok", true, "items", items);
    }

    @PostMapping("/workouts")
    public Map<String, Object> saveWorkout(
            @RequestHeader("X-Device-Id") String deviceId,
            @RequestBody Map<String, Object> body
    ) {
        return service.upsertWorkout(devices.requireUserId(deviceId), body);
    }

    @GetMapping("/workouts/{id}")
    public Map<String, Object> workout(
            @RequestHeader("X-Device-Id") String deviceId,
            @PathVariable("id") String id
    ) {
        return service.getWorkout(devices.requireUserId(deviceId), id);
    }

    @DeleteMapping("/workouts/{id}")
    public Map<String, Object> deleteWorkout(
            @RequestHeader("X-Device-Id") String deviceId,
            @PathVariable("id") String id
    ) {
        service.deleteWorkout(devices.requireUserId(deviceId), id);
        return Map.of("ok", true);
    }

    @GetMapping("/stats")
    public Map<String, Object> stats(
            @RequestHeader("X-Device-Id") String deviceId,
            @RequestParam(value = "period", defaultValue = "week") String period,
            @RequestParam(value = "type", required = false) String type,
            @RequestParam(value = "anchor", required = false) String anchor
    ) {
        return service.stats(devices.requireUserId(deviceId), period, type, anchor);
    }

    @PutMapping("/steps")
    public Map<String, Object> steps(
            @RequestHeader("X-Device-Id") String deviceId,
            @RequestBody Map<String, Object> body
    ) {
        return service.saveSteps(devices.requireUserId(deviceId), body);
    }

    @GetMapping("/sync")
    public Map<String, Object> pull(@RequestHeader("X-Device-Id") String deviceId) {
        return service.snapshot(devices.requireUserId(deviceId));
    }

    @PostMapping("/sync")
    public Map<String, Object> push(
            @RequestHeader("X-Device-Id") String deviceId,
            @RequestBody Map<String, Object> body
    ) {
        return service.sync(devices.requireUserId(deviceId), body);
    }

    @DeleteMapping("/data")
    public Map<String, Object> deleteData(@RequestHeader("X-Device-Id") String deviceId) {
        service.deleteWorkoutData(devices.requireUserId(deviceId));
        return Map.of("ok", true);
    }

    @DeleteMapping("/account")
    public Map<String, Object> deleteAccount(@RequestHeader("X-Device-Id") String deviceId) {
        service.deleteAccount(devices.requireUserId(deviceId), deviceId);
        return Map.of("ok", true);
    }
}
