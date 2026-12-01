package com.smartattend.attendance;

import com.smartattend.audit.AuditService;
import com.smartattend.catalog.CatalogService;
import com.smartattend.catalog.CourseOffering;
import com.smartattend.catalog.CourseOfferingRepository;
import com.smartattend.common.exception.ApiException;
import com.smartattend.profile.Enrollment;
import com.smartattend.profile.EnrollmentRepository;
import com.smartattend.profile.EnrollmentStatus;
import com.smartattend.profile.FacultyMapping;
import com.smartattend.profile.FacultyMappingRepository;
import com.smartattend.profile.FacultyMappingStatus;
import com.smartattend.profile.FacultyProfile;
import com.smartattend.profile.FacultyProfileRepository;
import com.smartattend.profile.StudentProfile;
import com.smartattend.profile.StudentProfileRepository;
import com.smartattend.realtime.SessionRealtimeService;
import com.smartattend.session.AttendanceSession;
import com.smartattend.session.SessionService;
import com.smartattend.session.SessionStatus;
import com.smartattend.user.Role;
import com.smartattend.user.User;
import com.smartattend.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class FacultyAttendanceService {

    private final FacultyProfileRepository facultyRepository;
    private final FacultyMappingRepository mappingRepository;
    private final CourseOfferingRepository offeringRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final AttendanceRecordRepository recordRepository;
    private final StudentProfileRepository studentRepository;
    private final RegisteredDeviceRepository deviceRepository;
    private final UserRepository userRepository;
    private final SessionService sessionService;
    private final CatalogService catalogService;
    private final AuditService auditService;
    private final AlertService alertService;
    private final SessionRealtimeService realtimeService;

    public FacultyAttendanceService(FacultyProfileRepository facultyRepository,
                                    FacultyMappingRepository mappingRepository,
                                    CourseOfferingRepository offeringRepository,
                                    EnrollmentRepository enrollmentRepository,
                                    AttendanceRecordRepository recordRepository,
                                    StudentProfileRepository studentRepository,
                                    RegisteredDeviceRepository deviceRepository,
                                    UserRepository userRepository,
                                    SessionService sessionService,
                                    CatalogService catalogService,
                                    AuditService auditService,
                                    AlertService alertService,
                                    SessionRealtimeService realtimeService) {
        this.facultyRepository = facultyRepository;
        this.mappingRepository = mappingRepository;
        this.offeringRepository = offeringRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.recordRepository = recordRepository;
        this.studentRepository = studentRepository;
        this.deviceRepository = deviceRepository;
        this.userRepository = userRepository;
        this.sessionService = sessionService;
        this.catalogService = catalogService;
        this.auditService = auditService;
        this.alertService = alertService;
        this.realtimeService = realtimeService;
    }

    @Transactional
    public AttendanceDtos.FacultyMappingDto requestMapping(Long facultyUserId, Long offeringId) {
        FacultyProfile faculty = facultyRepository.findByUserId(facultyUserId)
                .orElseThrow(() -> ApiException.notFound("FACULTY_PROFILE_NOT_FOUND", "Complete your faculty profile first"));
        CourseOffering offering = offeringRepository.findById(offeringId)
                .orElseThrow(() -> ApiException.notFound("OFFERING_NOT_FOUND", "Course offering not found"));

        FacultyMapping existing = mappingRepository.findByFacultyIdAndOfferingId(faculty.getId(), offeringId).orElse(null);
        if (existing != null) {
            if (existing.getStatus() == FacultyMappingStatus.REJECTED) {
                existing.setStatus(FacultyMappingStatus.PENDING);
                existing.setReviewedBy(null);
                existing.setReviewedAt(null);
                return toMappingDto(mappingRepository.save(existing));
            }
            throw ApiException.conflict("MAPPING_EXISTS", "Mapping already exists with status " + existing.getStatus());
        }

        FacultyMapping mapping = new FacultyMapping();
        mapping.setFaculty(faculty);
        mapping.setOffering(offering);
        mapping.setStatus(FacultyMappingStatus.PENDING);
        return toMappingDto(mappingRepository.save(mapping));
    }

    @Transactional(readOnly = true)
    public List<AttendanceDtos.FacultyMappingDto> getMyMappings(Long facultyUserId) {
        FacultyProfile faculty = facultyRepository.findByUserId(facultyUserId)
                .orElseThrow(() -> ApiException.notFound("FACULTY_PROFILE_NOT_FOUND", "Faculty profile not found"));
        return mappingRepository.findByFacultyId(faculty.getId()).stream()
                .map(this::toMappingDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<AttendanceDtos.FacultyMappingDto> listAdminMappings(FacultyMappingStatus status, Pageable pageable) {
        Page<FacultyMapping> page = status != null
                ? mappingRepository.findByStatus(status, pageable)
                : mappingRepository.findAll(pageable);
        return page.map(this::toMappingDto);
    }

    @Transactional
    public AttendanceDtos.FacultyMappingDto decideMapping(Long mappingId,
                                                          FacultyMappingStatus decision,
                                                          Long adminUserId,
                                                          String ipAddress) {
        if (decision != FacultyMappingStatus.APPROVED && decision != FacultyMappingStatus.REJECTED) {
            throw ApiException.badRequest("INVALID_DECISION", "Decision must be APPROVED or REJECTED");
        }
        FacultyMapping mapping = mappingRepository.findById(mappingId)
                .orElseThrow(() -> ApiException.notFound("MAPPING_NOT_FOUND", "Faculty mapping not found"));
        User reviewer = userRepository.getReferenceById(adminUserId);
        FacultyMappingStatus previous = mapping.getStatus();
        mapping.setStatus(decision);
        mapping.setReviewedBy(reviewer);
        mapping.setReviewedAt(Instant.now());
        mapping = mappingRepository.save(mapping);

        auditService.log(
                adminUserId,
                Role.ADMIN.name(),
                "MAPPING_DECISION",
                "FACULTY_MAPPING",
                String.valueOf(mapping.getId()),
                Map.of(
                        "previousStatus", previous.name(),
                        "decision", decision.name(),
                        "facultyId", mapping.getFaculty().getId(),
                        "offeringId", mapping.getOffering().getId()
                ),
                ipAddress
        );

        return toMappingDto(mapping);
    }

    @Transactional(readOnly = true)
    public List<AttendanceDtos.SessionRecordItem> getSessionRecords(Long sessionId, Long facultyUserId) {
        AttendanceSession session = sessionService.loadOwnedSession(sessionId, facultyUserId);
        List<Enrollment> enrollments = enrollmentRepository.findByOfferingIdAndStatus(
                session.getOffering().getId(), EnrollmentStatus.ACTIVE);
        Map<Long, AttendanceRecord> recordByStudent = recordRepository.findBySessionIdOrderByStudentRollNumberAsc(sessionId)
                .stream()
                .collect(Collectors.toMap(r -> r.getStudent().getId(), r -> r, (a, b) -> a));

        return enrollments.stream()
                .sorted(Comparator.comparing(e -> e.getStudent().getRollNumber()))
                .map(enrollment -> {
                    StudentProfile sp = enrollment.getStudent();
                    AttendanceRecord r = recordByStudent.get(sp.getId());
                    return new AttendanceDtos.SessionRecordItem(
                            r != null ? r.getId() : null,
                            sp.getId(),
                            sp.getRollNumber(),
                            sp.getUser().getFullName(),
                            r != null ? r.getStatus() : null,
                            r != null ? r.getMethod() : null,
                            r != null ? r.getMarkedAt() : null,
                            r != null ? r.getVerificationResult() : null,
                            r != null ? r.getDistanceM() : null,
                            r != null ? r.getRemarks() : null,
                            (r != null && r.getMarkedBy() != null) ? r.getMarkedBy().getFullName() : null
                    );
                })
                .toList();
    }

    @Transactional
    public AttendanceDtos.SessionRecordItem overrideRecord(Long sessionId,
                                                           Long studentId,
                                                           AttendanceDtos.ManualOverrideRequest req,
                                                           Long facultyUserId,
                                                           String ipAddress) {
        AttendanceSession session = sessionService.loadOwnedSession(sessionId, facultyUserId);
        if (!mappingRepository.existsByFacultyIdAndOfferingIdAndStatus(
                session.getFaculty().getId(), session.getOffering().getId(), FacultyMappingStatus.APPROVED)) {
            throw ApiException.forbidden("MAPPING_NOT_APPROVED", "Faculty mapping for this offering is not approved");
        }
        if (session.getStatus() == SessionStatus.CANCELLED || session.getStatus() == SessionStatus.SCHEDULED) {
            throw ApiException.badRequest("INVALID_SESSION_STATE", "Overrides are only allowed on OPEN or CLOSED sessions");
        }

        StudentProfile student = studentRepository.findById(studentId)
                .orElseThrow(() -> ApiException.notFound("STUDENT_NOT_FOUND", "Student not found"));
        if (!enrollmentRepository.existsByStudentIdAndOfferingIdAndStatus(
                studentId, session.getOffering().getId(), EnrollmentStatus.ACTIVE)) {
            throw ApiException.badRequest("STUDENT_NOT_ENROLLED", "Student is not actively enrolled in this offering");
        }

        User actor = userRepository.getReferenceById(facultyUserId);
        Instant now = Instant.now();
        AttendanceRecord record = recordRepository.findBySessionIdAndStudentId(sessionId, studentId).orElse(null);
        String oldStatus = record != null ? record.getStatus().name() : "UNMARKED";

        if (record == null) {
            record = new AttendanceRecord();
            record.setSession(session);
            record.setStudent(student);
        }
        record.setStatus(req.status());
        record.setMethod(AttendanceMethod.MANUAL_OVERRIDE);
        record.setMarkedAt(now);
        record.setMarkedBy(actor);
        record.setRemarks(req.reason().trim());
        record = recordRepository.save(record);

        auditService.log(
                facultyUserId,
                Role.FACULTY.name(),
                "ATTENDANCE_OVERRIDE",
                "ATTENDANCE_RECORD",
                String.valueOf(record.getId()),
                Map.of(
                        "sessionId", sessionId,
                        "studentId", studentId,
                        "oldStatus", oldStatus,
                        "newStatus", req.status().name(),
                        "reason", req.reason().trim()
                ),
                ipAddress
        );

        long presentCount = recordRepository.countBySessionIdAndStatusIn(
                sessionId, List.of(AttendanceStatus.PRESENT, AttendanceStatus.LATE));
        long totalEnrolled = enrollmentRepository.countByOfferingIdAndStatus(
                session.getOffering().getId(), EnrollmentStatus.ACTIVE);

        realtimeService.publishRecordUpdate(
                sessionId,
                student.getId(),
                student.getUser().getFullName(),
                student.getRollNumber(),
                record.getStatus(),
                record.getMarkedAt(),
                presentCount,
                totalEnrolled
        );

        if (session.getStatus() == SessionStatus.CLOSED) {
            alertService.recomputeAlertsForOffering(session.getOffering().getId());
        }

        return new AttendanceDtos.SessionRecordItem(
                record.getId(),
                student.getId(),
                student.getRollNumber(),
                student.getUser().getFullName(),
                record.getStatus(),
                record.getMethod(),
                record.getMarkedAt(),
                record.getVerificationResult(),
                record.getDistanceM(),
                record.getRemarks(),
                actor.getFullName()
        );
    }

    @Transactional
    public void resetStudentDevice(Long studentId, Long adminUserId, String ipAddress) {
        StudentProfile student = studentRepository.findById(studentId)
                .orElseThrow(() -> ApiException.notFound("STUDENT_NOT_FOUND", "Student profile not found"));
        List<RegisteredDevice> devices = deviceRepository.findByStudentId(student.getId());
        int revoked = 0;
        for (RegisteredDevice device : devices) {
            if (device.getStatus() == DeviceStatus.ACTIVE) {
                device.setStatus(DeviceStatus.REVOKED);
                deviceRepository.save(device);
                revoked++;
            }
        }

        auditService.log(
                adminUserId,
                Role.ADMIN.name(),
                "DEVICE_RESET",
                "STUDENT_PROFILE",
                String.valueOf(student.getId()),
                Map.of("studentId", student.getId(), "revokedCount", revoked),
                ipAddress
        );
    }

    private AttendanceDtos.FacultyMappingDto toMappingDto(FacultyMapping m) {
        return new AttendanceDtos.FacultyMappingDto(
                m.getId(),
                m.getFaculty().getId(),
                m.getFaculty().getEmployeeId(),
                m.getFaculty().getUser().getFullName(),
                m.getFaculty().getUser().getEmail(),
                catalogService.toOfferingDto(m.getOffering()),
                m.getStatus(),
                m.getReviewedAt()
        );
    }
}
