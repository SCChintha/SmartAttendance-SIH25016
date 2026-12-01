package com.smartattend.attendance;

import com.smartattend.catalog.CatalogDtos;
import com.smartattend.common.IpUtils;
import com.smartattend.security.UserPrincipal;
import com.smartattend.session.SessionDtos;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/student")
@PreAuthorize("hasRole('STUDENT')")
@Tag(name = "Student Attendance")
public class StudentController {

    private final StudentAttendanceService studentService;

    public StudentController(StudentAttendanceService studentService) {
        this.studentService = studentService;
    }

    @GetMapping("/offerings/available")
    @Operation(summary = "List course offerings available for the student's section")
    public List<CatalogDtos.OfferingResponse> availableOfferings(@AuthenticationPrincipal UserPrincipal principal) {
        return studentService.getAvailableOfferings(principal.getId());
    }

    @PostMapping("/enrollments")
    @Operation(summary = "Enroll in a course offering")
    public ResponseEntity<CatalogDtos.OfferingResponse> enroll(@AuthenticationPrincipal UserPrincipal principal,
                                                               @Valid @RequestBody AttendanceDtos.EnrollmentRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(studentService.enroll(principal.getId(), req.offeringId()));
    }

    @DeleteMapping("/enrollments/{offeringId}")
    @Operation(summary = "Drop enrollment from a course offering")
    public ResponseEntity<Void> dropEnrollment(@AuthenticationPrincipal UserPrincipal principal,
                                               @PathVariable Long offeringId) {
        studentService.dropEnrollment(principal.getId(), offeringId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/today")
    @Operation(summary = "Get today's sessions for the student's active enrollments")
    public List<SessionDtos.SessionSummary> today(@AuthenticationPrincipal UserPrincipal principal) {
        return studentService.getTodaySessions(principal.getId());
    }

    @GetMapping("/attendance/summary")
    @Operation(summary = "Get overall and per-subject attendance percentages and shortage metrics")
    public AttendanceDtos.StudentAttendanceSummaryResponse summary(@AuthenticationPrincipal UserPrincipal principal) {
        return studentService.getAttendanceSummary(principal.getId());
    }

    @GetMapping("/attendance/offerings/{id}/history")
    @Operation(summary = "Get session-by-session attendance history for an offering")
    public List<AttendanceDtos.StudentHistoryItem> history(@AuthenticationPrincipal UserPrincipal principal,
                                                           @PathVariable Long id) {
        return studentService.getOfferingHistory(principal.getId(), id);
    }

    @GetMapping("/alerts")
    @Operation(summary = "Get active attendance alerts for the student")
    public List<AttendanceDtos.StudentAlertDto> alerts(@AuthenticationPrincipal UserPrincipal principal) {
        return studentService.getAlerts(principal.getId());
    }

    @PostMapping("/alerts/{id}/acknowledge")
    @Operation(summary = "Acknowledge an attendance alert")
    public ResponseEntity<Void> acknowledgeAlert(@AuthenticationPrincipal UserPrincipal principal,
                                                 @PathVariable Long id) {
        studentService.acknowledgeAlert(principal.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/attendance/mark")
    @Operation(summary = "Mark attendance for an open session using QR token or 6-digit code")
    public ResponseEntity<AttendanceDtos.MarkAttendanceResponse> mark(@AuthenticationPrincipal UserPrincipal principal,
                                                                      @Valid @RequestBody AttendanceDtos.MarkAttendanceRequest req,
                                                                      HttpServletRequest request) {
        String ua = request.getHeader(HttpHeaders.USER_AGENT);
        String ip = IpUtils.extractClientIp(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(studentService.markAttendance(principal.getId(), req, ua, ip));
    }
}
