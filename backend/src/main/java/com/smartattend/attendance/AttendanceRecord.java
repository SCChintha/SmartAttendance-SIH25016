package com.smartattend.attendance;

import com.smartattend.common.BaseEntity;
import com.smartattend.profile.StudentProfile;
import com.smartattend.session.AttendanceSession;
import com.smartattend.user.User;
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

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "attendance_records",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_attendance_records_session_student",
                columnNames = {"session_id", "student_id"}
        ),
        indexes = {
                @Index(name = "idx_records_student_session", columnList = "student_id, session_id"),
                @Index(name = "idx_records_session_status", columnList = "session_id, status")
        }
)
public class AttendanceRecord extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private AttendanceSession session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private StudentProfile student;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private AttendanceStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "method", nullable = false, length = 20)
    private AttendanceMethod method;

    @Column(name = "marked_at", nullable = false, columnDefinition = "DATETIME(3)")
    private Instant markedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "marked_by")
    private User markedBy;

    @Column(name = "device_hash", length = 64, columnDefinition = "CHAR(64)")
    private String deviceHash;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "latitude", precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(name = "longitude", precision = 9, scale = 6)
    private BigDecimal longitude;

    @Column(name = "distance_m")
    private Integer distanceM;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_result", length = 30)
    private VerificationResult verificationResult;

    @Column(name = "remarks", length = 255)
    private String remarks;
}
