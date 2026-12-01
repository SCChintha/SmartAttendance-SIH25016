package com.smartattend.session;

import com.smartattend.catalog.CourseOffering;
import com.smartattend.common.BaseEntity;
import com.smartattend.profile.FacultyProfile;
import com.smartattend.timetable.TimetableSlot;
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
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "attendance_sessions",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_attendance_sessions_slot_date",
                columnNames = {"slot_id", "session_date"}
        ),
        indexes = {
                @Index(name = "idx_sessions_date_status", columnList = "session_date, status"),
                @Index(name = "idx_sessions_offering_status", columnList = "offering_id, status")
        }
)
public class AttendanceSession extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "slot_id", nullable = false)
    private TimetableSlot slot;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offering_id", nullable = false)
    private CourseOffering offering;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "faculty_id", nullable = false)
    private FacultyProfile faculty;

    @Column(name = "session_date", nullable = false)
    private LocalDate sessionDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SessionStatus status = SessionStatus.SCHEDULED;

    @Column(name = "opened_at", columnDefinition = "DATETIME(3)")
    private Instant openedAt;

    @Column(name = "closes_at", columnDefinition = "DATETIME(3)")
    private Instant closesAt;

    @Column(name = "closed_at", columnDefinition = "DATETIME(3)")
    private Instant closedAt;

    @Column(name = "qr_secret", nullable = false, length = 64)
    private String qrSecret;

    @Column(name = "rotation_seconds", nullable = false)
    private Integer rotationSeconds = 20;

    @Column(name = "late_after_minutes", nullable = false)
    private Integer lateAfterMinutes = 10;
}
