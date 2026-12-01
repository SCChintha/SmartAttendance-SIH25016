package com.smartattend.session;

import com.smartattend.attendance.AlertService;
import com.smartattend.attendance.AttendanceMethod;
import com.smartattend.attendance.AttendanceRecord;
import com.smartattend.attendance.AttendanceRecordRepository;
import com.smartattend.attendance.AttendanceStatus;
import com.smartattend.audit.AuditService;
import com.smartattend.audit.SettingsService;
import com.smartattend.common.HashUtils;
import com.smartattend.common.exception.ApiException;
import com.smartattend.config.AppProperties;
import com.smartattend.profile.Enrollment;
import com.smartattend.profile.EnrollmentRepository;
import com.smartattend.profile.EnrollmentStatus;
import com.smartattend.profile.FacultyMappingRepository;
import com.smartattend.profile.FacultyMappingStatus;
import com.smartattend.profile.FacultyProfile;
import com.smartattend.profile.FacultyProfileRepository;
import com.smartattend.timetable.TimetableSlot;
import com.smartattend.timetable.TimetableSlotRepository;
import com.smartattend.user.Role;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class SessionService {

    private final AttendanceSessionRepository sessionRepository;
    private final TimetableSlotRepository slotRepository;
    private final FacultyProfileRepository facultyRepository;
    private final FacultyMappingRepository facultyMappingRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final AttendanceRecordRepository recordRepository;
    private final SettingsService settingsService;
    private final QrTokenService qrTokenService;
    private final AlertService alertService;
    private final AuditService auditService;
    private final AppProperties properties;

    public SessionService(AttendanceSessionRepository sessionRepository,
                          TimetableSlotRepository slotRepository,
                          FacultyProfileRepository facultyRepository,
                          FacultyMappingRepository facultyMappingRepository,
                          EnrollmentRepository enrollmentRepository,
                          AttendanceRecordRepository recordRepository,
                          SettingsService settingsService,
                          QrTokenService qrTokenService,
                          AlertService alertService,
                          AuditService auditService,
                          AppProperties properties) {
        this.sessionRepository = sessionRepository;
        this.slotRepository = slotRepository;
        this.facultyRepository = facultyRepository;
        this.facultyMappingRepository = facultyMappingRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.recordRepository = recordRepository;
        this.settingsService = settingsService;
        this.qrTokenService = qrTokenService;
        this.alertService = alertService;
        this.auditService = auditService;
        this.properties = properties;
    }

    @Transactional
    public void generateSessionsForDate(LocalDate date) {
        int dow = date.getDayOfWeek().getValue();
        List<TimetableSlot> slots = slotRepository.findActiveForDate(dow, date);
        int rotationSec = settingsService.getQrRotationSeconds();
        int lateAfterMin = settingsService.getLateAfterMinutes();

        for (TimetableSlot slot : slots) {
            if (sessionRepository.existsBySlotIdAndSessionDate(slot.getId(), date)) {
                continue;
            }
            try {
                AttendanceSession session = new AttendanceSession();
                session.setSlot(slot);
                session.setOffering(slot.getOffering());
                session.setFaculty(slot.getFaculty());
                session.setSessionDate(date);
                session.setStatus(SessionStatus.SCHEDULED);
                session.setQrSecret(HashUtils.randomHex(32));
                session.setRotationSeconds(rotationSec);
                session.setLateAfterMinutes(lateAfterMin);
                sessionRepository.save(session);
            } catch (DataIntegrityViolationException ignored) {
                // Already created concurrently
            }
        }
    }

    @Transactional
    public List<SessionDtos.SessionSummary> getFacultyTodaySessions(Long facultyUserId) {
        FacultyProfile faculty = facultyRepository.findByUserId(facultyUserId)
                .orElseThrow(() -> ApiException.notFound("FACULTY_PROFILE_NOT_FOUND", "Faculty profile not found"));
        LocalDate today = LocalDate.now(properties.getZoneId());
        generateSessionsForDate(today);
        return sessionRepository.findByFacultyIdAndSessionDateOrderBySlotStartTimeAsc(faculty.getId(), today)
                .stream()
                .map(this::toSummary)
                .toList();
    }

    @Transactional
    public SessionDtos.SessionSummary openSession(Long sessionId, Long facultyUserId, String ipAddress) {
        AttendanceSession session = loadOwnedSession(sessionId, facultyUserId);
        if (!facultyMappingRepository.existsByFacultyIdAndOfferingIdAndStatus(
                session.getFaculty().getId(), session.getOffering().getId(), FacultyMappingStatus.APPROVED)) {
            throw ApiException.forbidden("MAPPING_NOT_APPROVED", "Faculty mapping for this offering is not approved");
        }
        if (session.getStatus() != SessionStatus.SCHEDULED) {
            throw ApiException.badRequest("INVALID_SESSION_STATE", "Only SCHEDULED sessions can be opened");
        }

        Instant now = Instant.now();
        ZonedDateTime slotStart = ZonedDateTime.of(session.getSessionDate(), session.getSlot().getStartTime(), properties.getZoneId());
        ZonedDateTime slotEnd = ZonedDateTime.of(session.getSessionDate(), session.getSlot().getEndTime(), properties.getZoneId());

        if (now.isBefore(slotStart.minusMinutes(10).toInstant()) || now.isAfter(slotEnd.toInstant())) {
            throw ApiException.badRequest(
                    "OUTSIDE_SESSION_WINDOW",
                    "Session can only be opened between 10 minutes before start_time and end_time"
            );
        }

        session.setStatus(SessionStatus.OPEN);
        session.setOpenedAt(now);
        session.setClosesAt(slotEnd.toInstant());
        session = sessionRepository.save(session);

        auditService.log(
                facultyUserId,
                Role.FACULTY.name(),
                "SESSION_OPENED",
                "ATTENDANCE_SESSION",
                String.valueOf(session.getId()),
                Map.of("offeringId", session.getOffering().getId(), "sessionDate", session.getSessionDate().toString()),
                ipAddress
        );

        return toSummary(session);
    }

    @Transactional
    public SessionDtos.SessionSummary closeSession(Long sessionId, Long facultyUserId, String ipAddress) {
        AttendanceSession session = loadOwnedSession(sessionId, facultyUserId);
        if (session.getStatus() != SessionStatus.OPEN) {
            throw ApiException.badRequest("INVALID_SESSION_STATE", "Only OPEN sessions can be closed");
        }
        AttendanceSession closed = finalizeClose(session, facultyUserId, Role.FACULTY.name(), ipAddress);
        return toSummary(closed);
    }

    @Transactional
    public SessionDtos.SessionSummary cancelSession(Long sessionId, Long facultyUserId, String ipAddress) {
        AttendanceSession session = loadOwnedSession(sessionId, facultyUserId);
        if (session.getStatus() != SessionStatus.SCHEDULED && session.getStatus() != SessionStatus.OPEN) {
            throw ApiException.badRequest("INVALID_SESSION_STATE", "Cannot cancel a closed or already cancelled session");
        }
        session.setStatus(SessionStatus.CANCELLED);
        session.setClosedAt(Instant.now());
        session = sessionRepository.save(session);

        auditService.log(
                facultyUserId,
                Role.FACULTY.name(),
                "SESSION_CANCELLED",
                "ATTENDANCE_SESSION",
                String.valueOf(session.getId()),
                Map.of("offeringId", session.getOffering().getId()),
                ipAddress
        );

        return toSummary(session);
    }

    @Transactional
    public void autoCloseExpiredSessions() {
        List<AttendanceSession> expired = sessionRepository.findByStatusAndClosesAtBefore(SessionStatus.OPEN, Instant.now());
        for (AttendanceSession session : expired) {
            finalizeClose(session, null, "SYSTEM", "127.0.0.1");
        }
    }

    @Transactional(readOnly = true)
    public SessionDtos.QrPayloadResponse getCurrentQr(Long sessionId, Long facultyUserId) {
        AttendanceSession session = loadOwnedSession(sessionId, facultyUserId);
        if (session.getStatus() != SessionStatus.OPEN) {
            throw ApiException.badRequest("SESSION_NOT_OPEN", "QR is only available while session is OPEN");
        }
        Instant now = Instant.now();
        int rotationSec = session.getRotationSeconds();
        long win = qrTokenService.currentWindow(now, rotationSec);
        String token = qrTokenService.generateQrToken(session.getId(), session.getQrSecret(), win);
        String code6 = qrTokenService.generateSixDigitCode(session.getId(), session.getQrSecret(), win);
        int remaining = qrTokenService.secondsRemaining(now, rotationSec);

        return new SessionDtos.QrPayloadResponse(
                session.getId(),
                token,
                code6,
                win,
                rotationSec,
                remaining,
                session.getClosesAt()
        );
    }

    private AttendanceSession finalizeClose(AttendanceSession session, Long actorUserId, String actorRole, String ipAddress) {
        Instant now = Instant.now();
        session.setStatus(SessionStatus.CLOSED);
        session.setClosedAt(now);
        session = sessionRepository.save(session);

        List<Enrollment> enrollments = enrollmentRepository.findByOfferingIdAndStatus(
                session.getOffering().getId(), EnrollmentStatus.ACTIVE);
        Set<Long> markedStudentIds = new HashSet<>(recordRepository.findStudentIdsWithRecordInSession(session.getId()));

        int autoAbsentCount = 0;
        for (Enrollment enrollment : enrollments) {
            Long studentId = enrollment.getStudent().getId();
            if (markedStudentIds.contains(studentId)) {
                continue;
            }
            try {
                AttendanceRecord absent = new AttendanceRecord();
                absent.setSession(session);
                absent.setStudent(enrollment.getStudent());
                absent.setStatus(AttendanceStatus.ABSENT);
                absent.setMethod(AttendanceMethod.AUTO_ABSENT);
                absent.setMarkedAt(now);
                absent.setRemarks("Auto-marked absent when session closed");
                recordRepository.save(absent);
                autoAbsentCount++;
            } catch (DataIntegrityViolationException ignored) {
                // Concurrent mark occurred just before close
            }
        }

        alertService.recomputeAlertsForOffering(session.getOffering().getId());

        auditService.log(
                actorUserId,
                actorRole,
                "SESSION_CLOSED",
                "ATTENDANCE_SESSION",
                String.valueOf(session.getId()),
                Map.of("autoAbsentCount", autoAbsentCount, "offeringId", session.getOffering().getId()),
                ipAddress
        );
        return session;
    }

    public AttendanceSession loadOwnedSession(Long sessionId, Long facultyUserId) {
        AttendanceSession session = sessionRepository.findWithDetailsById(sessionId)
                .orElseThrow(() -> ApiException.notFound("SESSION_NOT_FOUND", "Attendance session not found"));
        if (!session.getFaculty().getUser().getId().equals(facultyUserId)) {
            throw ApiException.forbidden("SESSION_OWNERSHIP_DENIED", "You do not own this attendance session");
        }
        return session;
    }

    public SessionDtos.SessionSummary toSummary(AttendanceSession s) {
        long presentCount = recordRepository.countBySessionIdAndStatusIn(
                s.getId(), List.of(AttendanceStatus.PRESENT, AttendanceStatus.LATE));
        long totalEnrolled = enrollmentRepository.countByOfferingIdAndStatus(
                s.getOffering().getId(), EnrollmentStatus.ACTIVE);
        return new SessionDtos.SessionSummary(
                s.getId(),
                s.getSlot().getId(),
                s.getOffering().getId(),
                s.getOffering().getSubject().getCode(),
                s.getOffering().getSubject().getName(),
                s.getOffering().getSection().getName(),
                s.getOffering().getSection().getDepartment().getCode(),
                s.getFaculty().getUser().getFullName(),
                s.getSlot().getRoom().getName(),
                s.getSlot().getRoom().getBuilding(),
                s.getSessionDate(),
                s.getSlot().getStartTime(),
                s.getSlot().getEndTime(),
                s.getStatus(),
                s.getOpenedAt(),
                s.getClosesAt(),
                s.getClosedAt(),
                s.getRotationSeconds(),
                s.getLateAfterMinutes(),
                presentCount,
                totalEnrolled
        );
    }
}
