package com.smartattend.attendance;

import com.smartattend.audit.SettingsService;
import com.smartattend.catalog.CourseOffering;
import com.smartattend.catalog.CourseOfferingRepository;
import com.smartattend.profile.Enrollment;
import com.smartattend.profile.EnrollmentRepository;
import com.smartattend.profile.EnrollmentStatus;
import com.smartattend.profile.StudentProfile;
import com.smartattend.session.AttendanceSession;
import com.smartattend.session.AttendanceSessionRepository;
import com.smartattend.session.SessionStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AlertService {

    private final EnrollmentRepository enrollmentRepository;
    private final AttendanceSessionRepository sessionRepository;
    private final AttendanceRecordRepository recordRepository;
    private final AttendanceAlertRepository alertRepository;
    private final CourseOfferingRepository offeringRepository;
    private final SettingsService settingsService;

    public AlertService(EnrollmentRepository enrollmentRepository,
                        AttendanceSessionRepository sessionRepository,
                        AttendanceRecordRepository recordRepository,
                        AttendanceAlertRepository alertRepository,
                        CourseOfferingRepository offeringRepository,
                        SettingsService settingsService) {
        this.enrollmentRepository = enrollmentRepository;
        this.sessionRepository = sessionRepository;
        this.recordRepository = recordRepository;
        this.alertRepository = alertRepository;
        this.offeringRepository = offeringRepository;
        this.settingsService = settingsService;
    }

    @Transactional
    public void recomputeAlertsForOffering(Long offeringId) {
        CourseOffering offering = offeringRepository.findById(offeringId).orElse(null);
        if (offering == null) {
            return;
        }
        int minPercent = settingsService.getMinAttendancePercent();
        int streakThreshold = settingsService.getAbsentStreakThreshold();

        List<AttendanceSession> closedSessions = sessionRepository
                .findByOfferingIdAndStatusOrderBySessionDateDesc(offeringId, SessionStatus.CLOSED);
        if (closedSessions.isEmpty()) {
            return;
        }

        List<Enrollment> enrollments = enrollmentRepository.findByOfferingIdAndStatus(offeringId, EnrollmentStatus.ACTIVE);
        for (Enrollment enrollment : enrollments) {
            StudentProfile student = enrollment.getStudent();
            List<AttendanceRecord> records = recordRepository
                    .findByStudentIdAndSessionOfferingIdOrderBySessionSessionDateDesc(student.getId(), offeringId);
            Map<Long, AttendanceRecord> bySession = records.stream()
                    .collect(Collectors.toMap(r -> r.getSession().getId(), r -> r, (a, b) -> a));

            long attended = 0;
            long excused = 0;
            int absentStreak = 0;
            boolean streakBroken = false;

            for (AttendanceSession session : closedSessions) {
                AttendanceRecord rec = bySession.get(session.getId());
                if (rec == null) {
                    continue;
                }
                if (rec.getStatus() == AttendanceStatus.EXCUSED) {
                    excused++;
                    continue;
                }
                if (rec.getStatus() == AttendanceStatus.PRESENT || rec.getStatus() == AttendanceStatus.LATE) {
                    attended++;
                    streakBroken = true;
                } else if (rec.getStatus() == AttendanceStatus.ABSENT && !streakBroken) {
                    absentStreak++;
                }
            }

            long conducted = Math.max(0, closedSessions.size() - excused);
            BigDecimal pct = AttendanceMath.calculatePercentage(attended, conducted);

            if (pct != null && pct.compareTo(BigDecimal.valueOf(minPercent)) < 0) {
                upsertAlert(student, offering, AlertType.LOW_ATTENDANCE, pct, null);
            }
            if (absentStreak >= streakThreshold) {
                upsertAlert(student, offering, AlertType.ABSENT_STREAK, pct, absentStreak);
            }
        }
    }

    private void upsertAlert(StudentProfile student,
                             CourseOffering offering,
                             AlertType type,
                             BigDecimal pct,
                             Integer streak) {
        AttendanceAlert alert = alertRepository
                .findByStudentIdAndOfferingIdAndTypeAndAcknowledged(student.getId(), offering.getId(), type, false)
                .orElseGet(() -> {
                    AttendanceAlert a = new AttendanceAlert();
                    a.setStudent(student);
                    a.setOffering(offering);
                    a.setType(type);
                    a.setAcknowledged(false);
                    return a;
                });
        alert.setPercentage(pct);
        alert.setStreakCount(streak);
        alertRepository.save(alert);
    }
}
