package com.smartattend.attendance;

import com.smartattend.common.BaseEntity;
import com.smartattend.profile.StudentProfile;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "registered_devices",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_registered_devices_student_hash",
                columnNames = {"student_id", "device_hash"}
        ),
        indexes = @Index(name = "idx_registered_devices_student_status", columnList = "student_id, status")
)
public class RegisteredDevice extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private StudentProfile student;

    @Column(name = "device_hash", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String deviceHash;

    @Column(name = "label", length = 120)
    private String label;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private DeviceStatus status = DeviceStatus.ACTIVE;

    @Column(name = "first_seen_at", nullable = false, columnDefinition = "DATETIME(3)")
    private Instant firstSeenAt;
}
