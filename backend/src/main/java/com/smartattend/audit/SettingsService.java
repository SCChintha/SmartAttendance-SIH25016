package com.smartattend.audit;

import com.smartattend.common.exception.ApiException;
import com.smartattend.user.Role;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class SettingsService {

    public static final String KEY_MIN_ATTENDANCE_PERCENT = "min_attendance_percent";
    public static final String KEY_ABSENT_STREAK_THRESHOLD = "absent_streak_threshold";
    public static final String KEY_GEOFENCE_ENFORCED = "geofence_enforced";
    public static final String KEY_QR_ROTATION_SECONDS = "qr_rotation_seconds";
    public static final String KEY_LATE_AFTER_MINUTES = "late_after_minutes";

    private final SystemSettingRepository settingRepository;
    private final AuditService auditService;

    public SettingsService(SystemSettingRepository settingRepository, AuditService auditService) {
        this.settingRepository = settingRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public SystemSettingsDto getSettings() {
        return new SystemSettingsDto(
                getInt(KEY_MIN_ATTENDANCE_PERCENT, 75),
                getInt(KEY_ABSENT_STREAK_THRESHOLD, 3),
                getBoolean(KEY_GEOFENCE_ENFORCED, false),
                getInt(KEY_QR_ROTATION_SECONDS, 20),
                getInt(KEY_LATE_AFTER_MINUTES, 10)
        );
    }

    @Transactional
    public SystemSettingsDto updateSettings(SystemSettingsDto req, Long actorUserId, String ipAddress) {
        Map<String, Object> before = Map.of(
                KEY_MIN_ATTENDANCE_PERCENT, getInt(KEY_MIN_ATTENDANCE_PERCENT, 75),
                KEY_ABSENT_STREAK_THRESHOLD, getInt(KEY_ABSENT_STREAK_THRESHOLD, 3),
                KEY_GEOFENCE_ENFORCED, getBoolean(KEY_GEOFENCE_ENFORCED, false),
                KEY_QR_ROTATION_SECONDS, getInt(KEY_QR_ROTATION_SECONDS, 20),
                KEY_LATE_AFTER_MINUTES, getInt(KEY_LATE_AFTER_MINUTES, 10)
        );

        saveSetting(KEY_MIN_ATTENDANCE_PERCENT, String.valueOf(req.minAttendancePercent()));
        saveSetting(KEY_ABSENT_STREAK_THRESHOLD, String.valueOf(req.absentStreakThreshold()));
        saveSetting(KEY_GEOFENCE_ENFORCED, String.valueOf(req.geofenceEnforced()));
        saveSetting(KEY_QR_ROTATION_SECONDS, String.valueOf(req.qrRotationSeconds()));
        saveSetting(KEY_LATE_AFTER_MINUTES, String.valueOf(req.lateAfterMinutes()));

        Map<String, Object> after = new LinkedHashMap<>();
        after.put(KEY_MIN_ATTENDANCE_PERCENT, req.minAttendancePercent());
        after.put(KEY_ABSENT_STREAK_THRESHOLD, req.absentStreakThreshold());
        after.put(KEY_GEOFENCE_ENFORCED, req.geofenceEnforced());
        after.put(KEY_QR_ROTATION_SECONDS, req.qrRotationSeconds());
        after.put(KEY_LATE_AFTER_MINUTES, req.lateAfterMinutes());

        auditService.log(
                actorUserId,
                Role.ADMIN.name(),
                "SETTINGS_UPDATED",
                "SYSTEM_SETTINGS",
                "GLOBAL",
                Map.of("before", before, "after", after),
                ipAddress
        );

        return req;
    }

    public int getMinAttendancePercent() {
        return getInt(KEY_MIN_ATTENDANCE_PERCENT, 75);
    }

    public int getAbsentStreakThreshold() {
        return getInt(KEY_ABSENT_STREAK_THRESHOLD, 3);
    }

    public boolean isGeofenceEnforced() {
        return getBoolean(KEY_GEOFENCE_ENFORCED, false);
    }

    public int getQrRotationSeconds() {
        return getInt(KEY_QR_ROTATION_SECONDS, 20);
    }

    public int getLateAfterMinutes() {
        return getInt(KEY_LATE_AFTER_MINUTES, 10);
    }

    private int getInt(String key, int fallback) {
        return settingRepository.findById(key)
                .map(s -> {
                    try {
                        return Integer.parseInt(s.getSettingValue().trim());
                    } catch (NumberFormatException e) {
                        throw ApiException.badRequest("INVALID_SETTING", "Invalid numeric setting: " + key);
                    }
                })
                .orElse(fallback);
    }

    private boolean getBoolean(String key, boolean fallback) {
        return settingRepository.findById(key)
                .map(s -> Boolean.parseBoolean(s.getSettingValue().trim()))
                .orElse(fallback);
    }

    private void saveSetting(String key, String value) {
        SystemSetting setting = settingRepository.findById(key).orElseGet(() -> {
            SystemSetting s = new SystemSetting();
            s.setSettingKey(key);
            return s;
        });
        setting.setSettingValue(value);
        settingRepository.save(setting);
    }

    public record SystemSettingsDto(
            @NotNull @Min(1) @Max(100) Integer minAttendancePercent,
            @NotNull @Min(1) @Max(30) Integer absentStreakThreshold,
            @NotNull Boolean geofenceEnforced,
            @NotNull @Min(5) @Max(120) Integer qrRotationSeconds,
            @NotNull @Min(0) @Max(120) Integer lateAfterMinutes
    ) {
    }
}
