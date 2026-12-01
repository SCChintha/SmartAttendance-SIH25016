package com.smartattend.export;

import com.opencsv.CSVWriter;
import com.smartattend.attendance.AttendanceMath;
import com.smartattend.attendance.AttendanceRecord;
import com.smartattend.attendance.AttendanceRecordRepository;
import com.smartattend.attendance.AttendanceStatus;
import com.smartattend.audit.AuditService;
import com.smartattend.audit.SettingsService;
import com.smartattend.catalog.CourseOffering;
import com.smartattend.catalog.CourseOfferingRepository;
import com.smartattend.common.exception.ApiException;
import com.smartattend.profile.Enrollment;
import com.smartattend.profile.EnrollmentRepository;
import com.smartattend.profile.EnrollmentStatus;
import com.smartattend.profile.FacultyMappingRepository;
import com.smartattend.profile.FacultyMappingStatus;
import com.smartattend.profile.FacultyProfile;
import com.smartattend.profile.FacultyProfileRepository;
import com.smartattend.profile.StudentProfile;
import com.smartattend.profile.StudentProfileRepository;
import com.smartattend.session.AttendanceSession;
import com.smartattend.session.AttendanceSessionRepository;
import com.smartattend.session.SessionStatus;
import com.smartattend.user.Role;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.OutputStreamWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class ExportService {

    private final CourseOfferingRepository offeringRepository;
    private final AttendanceSessionRepository sessionRepository;
    private final AttendanceRecordRepository recordRepository;
    private final StudentProfileRepository studentRepository;
    private final FacultyProfileRepository facultyRepository;
    private final FacultyMappingRepository mappingRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final SettingsService settingsService;
    private final AuditService auditService;

    public ExportService(CourseOfferingRepository offeringRepository,
            AttendanceSessionRepository sessionRepository,
            AttendanceRecordRepository recordRepository,
            StudentProfileRepository studentRepository,
            FacultyProfileRepository facultyRepository,
            FacultyMappingRepository mappingRepository,
            EnrollmentRepository enrollmentRepository,
            SettingsService settingsService,
            AuditService auditService) {
        this.offeringRepository = offeringRepository;
        this.sessionRepository = sessionRepository;
        this.recordRepository = recordRepository;
        this.studentRepository = studentRepository;
        this.facultyRepository = facultyRepository;
        this.mappingRepository = mappingRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.settingsService = settingsService;
        this.auditService = auditService;
    }

    @Transactional
    public ExportFile exportOfferingAttendance(Long offeringId,
            LocalDate from,
            LocalDate to,
            String format,
            Long actorUserId,
            Role actorRole,
            String ipAddress) {
        CourseOffering offering = offeringRepository.findById(offeringId)
                .orElseThrow(() -> ApiException.notFound("OFFERING_NOT_FOUND", "Course offering not found"));

        if (actorRole == Role.FACULTY) {
            FacultyProfile fp = facultyRepository.findByUserId(actorUserId)
                    .orElseThrow(() -> ApiException.forbidden("FORBIDDEN", "Faculty profile not found"));
            if (!mappingRepository.existsByFacultyIdAndOfferingIdAndStatus(
                    fp.getId(), offeringId, FacultyMappingStatus.APPROVED)) {
                throw ApiException.forbidden("FORBIDDEN", "You do not own this offering");
            }
        }

        List<AttendanceSession> sessions = sessionRepository.findByOfferingIdAndStatusOrderBySessionDateDesc(
                offeringId, SessionStatus.CLOSED)
                .stream()
                .filter(s -> (from == null || !s.getSessionDate().isBefore(from))
                        && (to == null || !s.getSessionDate().isAfter(to)))
                .toList();

        List<String[]> rows = new ArrayList<>();
        rows.add(new String[] { "Session ID", "Date", "Subject", "Roll Number", "Student Name", "Status", "Method",
                "Marked At", "Remarks" });
        for (AttendanceSession session : sessions) {
            List<AttendanceRecord> recs = recordRepository.findBySessionIdOrderByStudentRollNumberAsc(session.getId());
            for (AttendanceRecord r : recs) {
                rows.add(new String[] {
                        String.valueOf(session.getId()),
                        session.getSessionDate().toString(),
                        offering.getSubject().getCode(),
                        r.getStudent().getRollNumber(),
                        r.getStudent().getUser().getFullName(),
                        r.getStatus().name(),
                        r.getMethod().name(),
                        r.getMarkedAt().toString(),
                        r.getRemarks() != null ? r.getRemarks() : ""
                });
            }
        }

        auditService.log(
                actorUserId,
                actorRole.name(),
                "EXPORT_GENERATED",
                "OFFERING_ATTENDANCE",
                String.valueOf(offeringId),
                Map.of("format", normalizeFormat(format), "rowCount", Math.max(0, rows.size() - 1)),
                ipAddress);

        return buildFile("attendance-offering-" + offeringId, "Attendance", rows, format);
    }

    @Transactional
    public ExportFile exportStudentAttendance(Long studentIdOrUserId,
            String format,
            Long actorUserId,
            Role actorRole,
            String ipAddress) {
        StudentProfile student = studentRepository.findById(studentIdOrUserId)
                .orElseGet(() -> studentRepository.findByUserId(studentIdOrUserId)
                        .orElseThrow(() -> ApiException.notFound("STUDENT_NOT_FOUND", "Student not found")));

        if (actorRole == Role.STUDENT && !student.getUser().getId().equals(actorUserId)) {
            throw ApiException.forbidden("FORBIDDEN", "Students can only export their own attendance");
        }

        int minPct = settingsService.getMinAttendancePercent();
        List<Enrollment> enrollments = enrollmentRepository.findByStudentIdAndStatus(student.getId(),
                EnrollmentStatus.ACTIVE);
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[] { "Roll Number", "Student Name", "Subject Code", "Subject Name", "Attended", "Conducted",
                "Percentage", "Shortage" });

        for (Enrollment e : enrollments) {
            CourseOffering offering = e.getOffering();
            List<AttendanceSession> closed = sessionRepository
                    .findByOfferingIdAndStatusOrderBySessionDateDesc(offering.getId(), SessionStatus.CLOSED);
            List<AttendanceRecord> recs = recordRepository
                    .findByStudentIdAndSessionOfferingIdOrderBySessionSessionDateDesc(student.getId(),
                            offering.getId());

            long attended = recs.stream()
                    .filter(r -> r.getSession().getStatus() == SessionStatus.CLOSED)
                    .filter(r -> r.getStatus() == AttendanceStatus.PRESENT || r.getStatus() == AttendanceStatus.LATE)
                    .count();
            long excused = recs.stream()
                    .filter(r -> r.getSession().getStatus() == SessionStatus.CLOSED)
                    .filter(r -> r.getStatus() == AttendanceStatus.EXCUSED)
                    .count();
            long conducted = Math.max(0, closed.size() - excused);
            BigDecimal pct = AttendanceMath.calculatePercentage(attended, conducted);
            boolean shortage = pct != null && pct.compareTo(BigDecimal.valueOf(minPct)) < 0;

            rows.add(new String[] {
                    student.getRollNumber(),
                    student.getUser().getFullName(),
                    offering.getSubject().getCode(),
                    offering.getSubject().getName(),
                    String.valueOf(attended),
                    String.valueOf(conducted),
                    pct != null ? pct + "%" : "N/A",
                    shortage ? "YES" : "NO"
            });
        }

        auditService.log(
                actorUserId,
                actorRole.name(),
                "EXPORT_GENERATED",
                "STUDENT_ATTENDANCE",
                String.valueOf(student.getId()),
                Map.of("format", normalizeFormat(format), "rowCount", Math.max(0, rows.size() - 1)),
                ipAddress);

        return buildFile("student-" + student.getRollNumber() + "-attendance", "StudentReport", rows, format);
    }

    @Transactional
    public ExportFile exportShortageReport(Integer thresholdOverride,
            String format,
            Long actorUserId,
            Role actorRole,
            String ipAddress) {
        int threshold = thresholdOverride != null ? thresholdOverride : settingsService.getMinAttendancePercent();
        List<Enrollment> allActive = enrollmentRepository.findAll().stream()
                .filter(e -> e.getStatus() == EnrollmentStatus.ACTIVE)
                .toList();

        List<String[]> rows = new ArrayList<>();
        rows.add(new String[] { "Roll Number", "Student Name", "Section", "Subject Code", "Subject Name", "Attended",
                "Conducted", "Percentage", "Classes Needed" });

        for (Enrollment e : allActive) {
            StudentProfile sp = e.getStudent();
            CourseOffering offering = e.getOffering();
            List<AttendanceSession> closed = sessionRepository
                    .findByOfferingIdAndStatusOrderBySessionDateDesc(offering.getId(), SessionStatus.CLOSED);
            if (closed.isEmpty()) {
                continue;
            }
            List<AttendanceRecord> recs = recordRepository
                    .findByStudentIdAndSessionOfferingIdOrderBySessionSessionDateDesc(sp.getId(), offering.getId());
            long attended = recs.stream()
                    .filter(r -> r.getSession().getStatus() == SessionStatus.CLOSED)
                    .filter(r -> r.getStatus() == AttendanceStatus.PRESENT || r.getStatus() == AttendanceStatus.LATE)
                    .count();
            long excused = recs.stream()
                    .filter(r -> r.getSession().getStatus() == SessionStatus.CLOSED)
                    .filter(r -> r.getStatus() == AttendanceStatus.EXCUSED)
                    .count();
            long conducted = Math.max(0, closed.size() - excused);
            BigDecimal pct = AttendanceMath.calculatePercentage(attended, conducted);
            if (pct != null && pct.compareTo(BigDecimal.valueOf(threshold)) < 0) {
                int needed = AttendanceMath.classesNeededToReachThreshold(attended, conducted, threshold);
                rows.add(new String[] {
                        sp.getRollNumber(),
                        sp.getUser().getFullName(),
                        offering.getSection().getDepartment().getCode() + "-" + offering.getSection().getName(),
                        offering.getSubject().getCode(),
                        offering.getSubject().getName(),
                        String.valueOf(attended),
                        String.valueOf(conducted),
                        pct + "%",
                        String.valueOf(needed)
                });
            }
        }

        auditService.log(
                actorUserId,
                actorRole.name(),
                "EXPORT_GENERATED",
                "SHORTAGE_REPORT",
                String.valueOf(threshold),
                Map.of("format", normalizeFormat(format), "threshold", threshold, "rowCount",
                        Math.max(0, rows.size() - 1)),
                ipAddress);

        return buildFile("shortage-report-" + threshold, "Shortage", rows, format);
    }

    private String normalizeFormat(String format) {
        return "xlsx".equalsIgnoreCase(format) ? "xlsx" : "csv";
    }

    private ExportFile buildFile(String baseName, String sheetName, List<String[]> rows, String format) {
        if ("xlsx".equalsIgnoreCase(format)) {
            try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                Sheet sheet = workbook.createSheet(sheetName);
                for (int i = 0; i < rows.size(); i++) {
                    Row row = sheet.createRow(i);
                    String[] cols = rows.get(i);
                    for (int j = 0; j < cols.length; j++) {
                        row.createCell(j).setCellValue(cols[j] != null ? cols[j] : "");
                    }
                }
                workbook.write(out);
                return new ExportFile(
                        baseName + ".xlsx",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        out.toByteArray());
            } catch (Exception e) {
                throw new IllegalStateException("Failed to generate XLSX export", e);
            }
        }

        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
                CSVWriter writer = new CSVWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8))) {
            for (String[] row : rows) {
                String[] safeRow = new String[row.length];
                for (int i = 0; i < row.length; i++) {
                    safeRow[i] = sanitizeCsvCell(row[i]);
                }
                writer.writeNext(safeRow);
            }
            writer.flush();
            return new ExportFile(baseName + ".csv", "text/csv; charset=UTF-8", out.toByteArray());
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate CSV export", e);
        }
    }

    private String sanitizeCsvCell(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        char first = value.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return "'" + value;
        }
        return value;
    }

    public record ExportFile(String filename, String contentType, byte[] bytes) {
    }
}
