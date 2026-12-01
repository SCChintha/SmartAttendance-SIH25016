package com.smartattend.attendance;

import com.smartattend.audit.AuditService;
import com.smartattend.audit.SettingsService;
import com.smartattend.catalog.CatalogDtos;
import com.smartattend.catalog.CatalogService;
import com.smartattend.catalog.CourseOffering;
import com.smartattend.catalog.CourseOfferingRepository;
import com.smartattend.catalog.Room;
import com.smartattend.common.HashUtils;
import com.smartattend.common.exception.ApiException;
import com.smartattend.config.AppProperties;
import com.smartattend.profile.Enrollment;
import com.smartattend.profile.EnrollmentRepository;
import com.smartattend.profile.EnrollmentStatus;
import com.smartattend.profile.StudentProfile;
import com.smartattend.profile.StudentProfileRepository;
import com.smartattend.realtime.SessionRealtimeService;
import com.smartattend.session.AttendanceSession;
import com.smartattend.session.AttendanceSessionRepository;
import com.smartattend.session.QrTokenService;
import com.smartattend.session.SessionDtos;
import com.smartattend.session.SessionService;
import com.smartattend.session.SessionStatus;
import com.smartattend.user.Role;
import com.smartattend.user.UserStatus;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class StudentAttendanceService {

        private final StudentProfileRepository studentRepository;
        private final CourseOfferingRepository offeringRepository;
        private final EnrollmentRepository enrollmentRepository;
        private final AttendanceSessionRepository sessionRepository;
        private final AttendanceRecordRepository recordRepository;
        private final RegisteredDeviceRepository deviceRepository;
        private final AttendanceAlertRepository alertRepository;
        private final SettingsService settingsService;
        private final QrTokenService qrTokenService;
        private final AuditService auditService;
        private final SessionService sessionService;
        private final SessionRealtimeService realtimeService;
        private final CatalogService catalogService;
        private final AttendanceRateLimiter rateLimiter;
        private final AppProperties properties;

        public StudentAttendanceService(StudentProfileRepository studentRepository,
                        CourseOfferingRepository offeringRepository,
                        EnrollmentRepository enrollmentRepository,
                        AttendanceSessionRepository sessionRepository,
                        AttendanceRecordRepository recordRepository,
                        RegisteredDeviceRepository deviceRepository,
                        AttendanceAlertRepository alertRepository,
                        SettingsService settingsService,
                        QrTokenService qrTokenService,
                        AuditService auditService,
                        SessionService sessionService,
                        SessionRealtimeService realtimeService,
                        CatalogService catalogService,
                        AttendanceRateLimiter rateLimiter,
                        AppProperties properties) {
                this.studentRepository = studentRepository;
                this.offeringRepository = offeringRepository;
                this.enrollmentRepository = enrollmentRepository;
                this.sessionRepository = sessionRepository;
                this.recordRepository = recordRepository;
                this.deviceRepository = deviceRepository;
                this.alertRepository = alertRepository;
                this.settingsService = settingsService;
                this.qrTokenService = qrTokenService;
                this.auditService = auditService;
                this.sessionService = sessionService;
                this.realtimeService = realtimeService;
                this.catalogService = catalogService;
                this.rateLimiter = rateLimiter;
                this.properties = properties;
        }

        @Transactional(readOnly = true)
        public List<CatalogDtos.OfferingResponse> getAvailableOfferings(Long userId) {
                StudentProfile student = loadStudent(userId);
                return offeringRepository.findBySectionId(student.getSection().getId())
                                .stream()
                                .map(catalogService::toOfferingDto)
                                .toList();
        }

        @Transactional
        public CatalogDtos.OfferingResponse enroll(Long userId, Long offeringId) {
                StudentProfile student = loadActiveStudent(userId);
                CourseOffering offering = offeringRepository.findById(offeringId)
                                .orElseThrow(() -> ApiException.notFound("OFFERING_NOT_FOUND",
                                                "Course offering not found"));
                if (!offering.getSection().getId().equals(student.getSection().getId())) {
                        throw ApiException.badRequest("SECTION_MISMATCH", "Offering does not belong to your section");
                }
                Enrollment enrollment = enrollmentRepository.findByStudentIdAndOfferingId(student.getId(), offeringId)
                                .orElseGet(Enrollment::new);
                enrollment.setStudent(student);
                enrollment.setOffering(offering);
                enrollment.setStatus(EnrollmentStatus.ACTIVE);
                enrollmentRepository.save(enrollment);
                return catalogService.toOfferingDto(offering);
        }

        @Transactional
        public void dropEnrollment(Long userId, Long offeringId) {
                StudentProfile student = loadActiveStudent(userId);
                Enrollment enrollment = enrollmentRepository.findByStudentIdAndOfferingId(student.getId(), offeringId)
                                .orElseThrow(() -> ApiException.notFound("ENROLLMENT_NOT_FOUND",
                                                "Enrollment not found"));
                enrollment.setStatus(EnrollmentStatus.DROPPED);
                enrollmentRepository.save(enrollment);
        }

        @Transactional
        public List<SessionDtos.SessionSummary> getTodaySessions(Long userId) {
                StudentProfile student = loadActiveStudent(userId);
                LocalDate today = LocalDate.now(properties.getZoneId());
                sessionService.generateSessionsForDate(today);

                List<Long> offeringIds = enrollmentRepository
                                .findByStudentIdAndStatus(student.getId(), EnrollmentStatus.ACTIVE)
                                .stream()
                                .map(e -> e.getOffering().getId())
                                .toList();
                if (offeringIds.isEmpty()) {
                        return List.of();
                }
                return sessionRepository.findByOfferingIdInAndSessionDateOrderBySlotStartTimeAsc(offeringIds, today)
                                .stream()
                                .map(sessionService::toSummary)
                                .toList();
        }

        @Transactional(readOnly = true)
        public AttendanceDtos.StudentAttendanceSummaryResponse getAttendanceSummary(Long userId) {
                StudentProfile student = loadActiveStudent(userId);
                int minPercent = settingsService.getMinAttendancePercent();
                List<Enrollment> enrollments = enrollmentRepository.findByStudentIdAndStatus(student.getId(),
                                EnrollmentStatus.ACTIVE);

                long totalAttended = 0;
                long totalConducted = 0;
                List<AttendanceDtos.OfferingAttendanceSummary> items = new ArrayList<>();

                for (Enrollment enrollment : enrollments) {
                        CourseOffering offering = enrollment.getOffering();
                        List<AttendanceSession> closed = sessionRepository
                                        .findByOfferingIdAndStatusOrderBySessionDateDesc(offering.getId(),
                                                        SessionStatus.CLOSED);
                        List<AttendanceSession> cancelled = sessionRepository
                                        .findByOfferingIdAndStatusOrderBySessionDateDesc(offering.getId(),
                                                        SessionStatus.CANCELLED);
                        List<AttendanceRecord> records = recordRepository
                                        .findByStudentIdAndSessionOfferingIdOrderBySessionSessionDateDesc(
                                                        student.getId(), offering.getId());

                        long attended = 0;
                        long excused = 0;
                        for (AttendanceRecord r : records) {
                                if (r.getSession().getStatus() != SessionStatus.CLOSED) {
                                        continue;
                                }
                                if (r.getStatus() == AttendanceStatus.PRESENT
                                                || r.getStatus() == AttendanceStatus.LATE) {
                                        attended++;
                                } else if (r.getStatus() == AttendanceStatus.EXCUSED) {
                                        excused++;
                                }
                        }

                        long conducted = Math.max(0, closed.size() - excused);
                        BigDecimal pct = AttendanceMath.calculatePercentage(attended, conducted);
                        boolean shortage = pct != null && pct.compareTo(BigDecimal.valueOf(minPercent)) < 0;
                        int needed = AttendanceMath.classesNeededToReachThreshold(attended, conducted, minPercent);

                        totalAttended += attended;
                        totalConducted += conducted;

                        items.add(new AttendanceDtos.OfferingAttendanceSummary(
                                        offering.getId(),
                                        offering.getSubject().getCode(),
                                        offering.getSubject().getName(),
                                        offering.getSection().getName(),
                                        attended,
                                        conducted,
                                        excused,
                                        cancelled.size(),
                                        pct,
                                        shortage,
                                        needed));
                }

                BigDecimal overall = AttendanceMath.calculatePercentage(totalAttended, totalConducted);
                return new AttendanceDtos.StudentAttendanceSummaryResponse(
                                minPercent,
                                totalAttended,
                                totalConducted,
                                overall,
                                items);
        }

        @Transactional(readOnly = true)
        public List<AttendanceDtos.StudentHistoryItem> getOfferingHistory(Long userId, Long offeringId) {
                StudentProfile student = loadActiveStudent(userId);
                if (!enrollmentRepository.existsByStudentIdAndOfferingIdAndStatus(
                                student.getId(), offeringId, EnrollmentStatus.ACTIVE)) {
                        throw ApiException.forbidden("NOT_ENROLLED", "You are not enrolled in this course offering");
                }
                return recordRepository
                                .findByStudentIdAndSessionOfferingIdOrderBySessionSessionDateDesc(student.getId(),
                                                offeringId)
                                .stream()
                                .map(r -> new AttendanceDtos.StudentHistoryItem(
                                                r.getId(),
                                                r.getSession().getId(),
                                                r.getSession().getSessionDate(),
                                                r.getSession().getSlot().getRoom().getName(),
                                                r.getStatus(),
                                                r.getMethod(),
                                                r.getMarkedAt(),
                                                r.getVerificationResult(),
                                                r.getRemarks()))
                                .toList();
        }

        @Transactional(readOnly = true)
        public List<AttendanceDtos.StudentAlertDto> getAlerts(Long userId) {
                StudentProfile student = loadActiveStudent(userId);
                return alertRepository.findByStudentIdAndAcknowledgedFalseOrderByCreatedAtDesc(student.getId())
                                .stream()
                                .map(a -> new AttendanceDtos.StudentAlertDto(
                                                a.getId(),
                                                a.getOffering().getId(),
                                                a.getOffering().getSubject().getCode(),
                                                a.getOffering().getSubject().getName(),
                                                a.getType(),
                                                a.getPercentage(),
                                                a.getStreakCount(),
                                                a.isAcknowledged(),
                                                a.getCreatedAt()))
                                .toList();
        }

        @Transactional
        public void acknowledgeAlert(Long userId, Long alertId) {
                StudentProfile student = loadActiveStudent(userId);
                AttendanceAlert alert = alertRepository.findById(alertId)
                                .orElseThrow(() -> ApiException.notFound("ALERT_NOT_FOUND", "Alert not found"));
                if (!alert.getStudent().getId().equals(student.getId())) {
                        throw ApiException.forbidden("FORBIDDEN", "Cannot acknowledge another student's alert");
                }
                alert.setAcknowledged(true);
                alertRepository.save(alert);
        }

        @Transactional(noRollbackFor = ApiException.class)
        public AttendanceDtos.MarkAttendanceResponse markAttendance(Long userId,
                        AttendanceDtos.MarkAttendanceRequest req,
                        String userAgent,
                        String ipAddress) {
                rateLimiter.checkAllowed(userId);
                Instant now = Instant.now();

                // 1. Session status = OPEN and now <= closes_at
                AttendanceSession session = sessionRepository.findWithDetailsById(req.sessionId())
                                .orElseThrow(() -> ApiException.notFound("SESSION_NOT_FOUND",
                                                "Attendance session not found"));
                if (session.getStatus() != SessionStatus.OPEN
                                || session.getClosesAt() == null
                                || now.isAfter(session.getClosesAt())) {
                        throw ApiException.badRequest("SESSION_NOT_OPEN", "Attendance session is not currently open");
                }

                // 2. Student is ACTIVE and enrolled (ACTIVE) in the session's offering
                StudentProfile student = studentRepository.findByUserId(userId)
                                .orElseThrow(() -> ApiException.forbidden("STUDENT_NOT_ENROLLED",
                                                "Student profile not found"));
                if (student.getUser().getStatus() != UserStatus.ACTIVE) {
                        throw ApiException.forbidden("STUDENT_NOT_ACTIVE", "Student account is not active");
                }
                if (!enrollmentRepository.existsByStudentIdAndOfferingIdAndStatus(
                                student.getId(), session.getOffering().getId(), EnrollmentStatus.ACTIVE)) {
                        throw ApiException.forbidden("STUDENT_NOT_ENROLLED",
                                        "Student is not actively enrolled in this offering");
                }

                // 3. No existing record for (session, student)
                if (recordRepository.existsBySessionIdAndStudentId(session.getId(), student.getId())) {
                        throw ApiException.conflict("ALREADY_MARKED",
                                        "Attendance has already been marked for this session");
                }

                // 4. QR/code token is valid (current or previous window)
                QrTokenService.VerificationOutcome tokenOutcome = qrTokenService.verify(
                                session.getId(), session.getQrSecret(), session.getRotationSeconds(), req.token(), now);
                if (!tokenOutcome.valid()) {
                        throw ApiException.badRequest("INVALID_TOKEN", "Invalid or expired QR/attendance code");
                }

                // 5. Device verification (auto-register first device, else must match ACTIVE
                // device)
                String ua = userAgent != null ? userAgent : "unknown";
                String deviceHash = HashUtils.sha256Hex(req.deviceId().trim() + "|" + ua);
                RegisteredDevice activeDevice = deviceRepository
                                .findByStudentIdAndStatus(student.getId(), DeviceStatus.ACTIVE)
                                .orElse(null);
                if (activeDevice == null) {
                        RegisteredDevice created = new RegisteredDevice();
                        created.setStudent(student);
                        created.setDeviceHash(deviceHash);
                        created.setLabel(ua.length() > 120 ? ua.substring(0, 120) : ua);
                        created.setStatus(DeviceStatus.ACTIVE);
                        created.setFirstSeenAt(now);
                        deviceRepository.save(created);
                } else if (!activeDevice.getDeviceHash().equals(deviceHash)) {
                        auditService.log(
                                        userId,
                                        Role.STUDENT.name(),
                                        "DEVICE_FLAGGED",
                                        "ATTENDANCE_SESSION",
                                        String.valueOf(session.getId()),
                                        Map.of("studentId", student.getId(), "expectedHash",
                                                        activeDevice.getDeviceHash(), "receivedHash", deviceHash),
                                        ipAddress);
                        throw ApiException.forbidden(
                                        "DEVICE_FLAGGED",
                                        "Unrecognized device. Request an admin device reset to switch devices.");
                }

                // 6. Same device_hash must not have marked any other student in this session
                if (recordRepository.existsBySessionIdAndDeviceHashAndStudentIdNot(
                                session.getId(), deviceHash, student.getId())) {
                        auditService.log(
                                        userId,
                                        Role.STUDENT.name(),
                                        "SUSPECTED_PROXY",
                                        "ATTENDANCE_SESSION",
                                        String.valueOf(session.getId()),
                                        Map.of("studentId", student.getId(), "deviceHash", deviceHash),
                                        ipAddress);
                        throw ApiException.forbidden(
                                        "PROXY_SUSPECTED",
                                        "This device has already been used to mark another student in this session");
                }

                // 7. Geofence (only if geofence_enforced and room has coordinates)
                Room room = session.getSlot().getRoom();
                Integer distanceMeters = null;
                if (room.getLatitude() != null && room.getLongitude() != null
                                && req.latitude() != null && req.longitude() != null) {
                        distanceMeters = AttendanceMath.haversineMeters(
                                        req.latitude().doubleValue(), req.longitude().doubleValue(),
                                        room.getLatitude().doubleValue(), room.getLongitude().doubleValue());
                }
                if (settingsService.isGeofenceEnforced()
                                && room.getLatitude() != null && room.getLongitude() != null) {
                        if (distanceMeters == null || distanceMeters > room.getGeofenceRadiusM()) {
                                auditService.log(
                                                userId,
                                                Role.STUDENT.name(),
                                                "GEO_FAIL",
                                                "ATTENDANCE_SESSION",
                                                String.valueOf(session.getId()),
                                                Map.of(
                                                                "studentId", student.getId(),
                                                                "distanceM",
                                                                distanceMeters != null ? distanceMeters : -1,
                                                                "allowedRadiusM", room.getGeofenceRadiusM()),
                                                ipAddress);
                                throw ApiException.forbidden(
                                                "GEO_FAIL",
                                                "You appear to be outside the classroom geofence radius ("
                                                                + room.getGeofenceRadiusM() + "m)");
                        }
                }

                // 8. status = LATE if now > opened_at + late_after_minutes, else PRESENT
                Instant lateCutoff = session.getOpenedAt().plus(session.getLateAfterMinutes(), ChronoUnit.MINUTES);
                AttendanceStatus status = now.isAfter(lateCutoff) ? AttendanceStatus.LATE : AttendanceStatus.PRESENT;

                AttendanceRecord record = new AttendanceRecord();
                record.setSession(session);
                record.setStudent(student);
                record.setStatus(status);
                record.setMethod(tokenOutcome.method());
                record.setMarkedAt(now);
                record.setDeviceHash(deviceHash);
                record.setIpAddress(ipAddress);
                record.setLatitude(req.latitude());
                record.setLongitude(req.longitude());
                record.setDistanceM(distanceMeters);
                record.setVerificationResult(VerificationResult.VERIFIED);

                try {
                        record = recordRepository.save(record);
                } catch (DataIntegrityViolationException ex) {
                        throw ApiException.conflict("ALREADY_MARKED",
                                        "Attendance has already been marked for this session");
                }

                auditService.log(
                                userId,
                                Role.STUDENT.name(),
                                "ATTENDANCE_MARKED",
                                "ATTENDANCE_RECORD",
                                String.valueOf(record.getId()),
                                Map.of(
                                                "sessionId", session.getId(),
                                                "studentId", student.getId(),
                                                "status", status.name(),
                                                "method", tokenOutcome.method().name()),
                                ipAddress);

                long presentCount = recordRepository.countBySessionIdAndStatusIn(
                                session.getId(), List.of(AttendanceStatus.PRESENT, AttendanceStatus.LATE));
                long totalEnrolled = enrollmentRepository.countByOfferingIdAndStatus(
                                session.getOffering().getId(), EnrollmentStatus.ACTIVE);

                realtimeService.publishRecordUpdate(
                                session.getId(),
                                student.getId(),
                                student.getUser().getFullName(),
                                student.getRollNumber(),
                                record.getStatus(),
                                record.getMarkedAt(),
                                presentCount,
                                totalEnrolled);

                return new AttendanceDtos.MarkAttendanceResponse(
                                record.getId(),
                                session.getId(),
                                record.getStatus(),
                                record.getMethod(),
                                record.getVerificationResult(),
                                record.getMarkedAt(),
                                record.getDistanceM());
        }

        private StudentProfile loadStudent(Long userId) {
                return studentRepository.findByUserId(userId)
                                .orElseThrow(() -> ApiException.notFound("STUDENT_PROFILE_NOT_FOUND",
                                                "Complete your student profile first"));
        }

        private StudentProfile loadActiveStudent(Long userId) {
                StudentProfile student = loadStudent(userId);
                if (student.getUser().getStatus() != UserStatus.ACTIVE) {
                        throw ApiException.forbidden("PROFILE_INCOMPLETE", "Student account must be ACTIVE");
                }
                return student;
        }
}
