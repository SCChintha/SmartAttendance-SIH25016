CREATE TRIGGER trg_audit_logs_no_update
BEFORE UPDATE ON audit_logs
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'audit_logs is append-only; UPDATE is prohibited';
END;

CREATE TRIGGER trg_audit_logs_no_delete
BEFORE DELETE ON audit_logs
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'audit_logs is append-only; DELETE is prohibited';
END;

INSERT INTO system_settings (setting_key, setting_value) VALUES
    ('min_attendance_percent', '75'),
    ('absent_streak_threshold', '3'),
    ('geofence_enforced', 'false'),
    ('qr_rotation_seconds', '20'),
    ('late_after_minutes', '10');
