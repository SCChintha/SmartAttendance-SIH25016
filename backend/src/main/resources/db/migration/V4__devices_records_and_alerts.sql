CREATE TABLE registered_devices (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT NOT NULL,
    device_hash CHAR(64) NOT NULL,
    label VARCHAR(120) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    first_seen_at DATETIME(3) NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT uk_registered_devices_student_hash UNIQUE (student_id, device_hash),
    CONSTRAINT chk_registered_devices_status CHECK (status IN ('ACTIVE', 'REVOKED')),
    CONSTRAINT fk_registered_devices_student FOREIGN KEY (student_id) REFERENCES student_profiles(id),
    INDEX idx_registered_devices_student_status (student_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE attendance_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    method VARCHAR(20) NOT NULL,
    marked_at DATETIME(3) NOT NULL,
    marked_by BIGINT NULL,
    device_hash CHAR(64) NULL,
    ip_address VARCHAR(45) NULL,
    latitude DECIMAL(9,6) NULL,
    longitude DECIMAL(9,6) NULL,
    distance_m INT NULL,
    verification_result VARCHAR(30) NULL,
    remarks VARCHAR(255) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT uk_attendance_records_session_student UNIQUE (session_id, student_id),
    CONSTRAINT chk_attendance_records_status CHECK (status IN ('PRESENT', 'LATE', 'ABSENT', 'EXCUSED')),
    CONSTRAINT chk_attendance_records_method CHECK (method IN ('QR', 'CODE', 'MANUAL_OVERRIDE', 'AUTO_ABSENT')),
    CONSTRAINT chk_attendance_records_verification CHECK (verification_result IS NULL OR verification_result IN ('VERIFIED', 'GEO_FAIL_FLAGGED', 'DEVICE_FLAGGED')),
    CONSTRAINT fk_attendance_records_session FOREIGN KEY (session_id) REFERENCES attendance_sessions(id),
    CONSTRAINT fk_attendance_records_student FOREIGN KEY (student_id) REFERENCES student_profiles(id),
    CONSTRAINT fk_attendance_records_marked_by FOREIGN KEY (marked_by) REFERENCES users(id),
    INDEX idx_records_student_session (student_id, session_id),
    INDEX idx_records_session_status (session_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE attendance_alerts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT NOT NULL,
    offering_id BIGINT NOT NULL,
    type VARCHAR(30) NOT NULL,
    percentage DECIMAL(5,2) NULL,
    streak_count INT NULL,
    acknowledged BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT uk_attendance_alerts_unique UNIQUE (student_id, offering_id, type, acknowledged),
    CONSTRAINT chk_attendance_alerts_type CHECK (type IN ('LOW_ATTENDANCE', 'ABSENT_STREAK')),
    CONSTRAINT fk_attendance_alerts_student FOREIGN KEY (student_id) REFERENCES student_profiles(id),
    CONSTRAINT fk_attendance_alerts_offering FOREIGN KEY (offering_id) REFERENCES course_offerings(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
