package com.smartattend.attendance;

import com.smartattend.common.IpUtils;
import com.smartattend.security.UserPrincipal;
import com.smartattend.session.SessionDtos;
import com.smartattend.session.SessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/faculty")
@PreAuthorize("hasRole('FACULTY')")
@Tag(name = "Faculty Attendance")
public class FacultyController {

    private final FacultyAttendanceService facultyService;
    private final SessionService sessionService;

    public FacultyController(FacultyAttendanceService facultyService, SessionService sessionService) {
        this.facultyService = facultyService;
        this.sessionService = sessionService;
    }

    @PostMapping("/mappings")
    @Operation(summary = "Request faculty mapping to a course offering")
    public ResponseEntity<AttendanceDtos.FacultyMappingDto> requestMapping(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AttendanceDtos.FacultyMappingRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(facultyService.requestMapping(principal.getId(), req.offeringId()));
    }

    @GetMapping("/mappings")
    @Operation(summary = "List faculty's offering mappings and approval status")
    public List<AttendanceDtos.FacultyMappingDto> myMappings(@AuthenticationPrincipal UserPrincipal principal) {
        return facultyService.getMyMappings(principal.getId());
    }

    @GetMapping("/today")
    @Operation(summary = "List today's attendance sessions for this faculty")
    public List<SessionDtos.SessionSummary> today(@AuthenticationPrincipal UserPrincipal principal) {
        return sessionService.getFacultyTodaySessions(principal.getId());
    }

    @PostMapping("/sessions/{id}/open")
    @Operation(summary = "Open a scheduled attendance session")
    public SessionDtos.SessionSummary open(@PathVariable Long id,
                                           @AuthenticationPrincipal UserPrincipal principal,
                                           HttpServletRequest request) {
        return sessionService.openSession(id, principal.getId(), IpUtils.extractClientIp(request));
    }

    @PostMapping("/sessions/{id}/close")
    @Operation(summary = "Close an open attendance session and auto-mark absent students")
    public SessionDtos.SessionSummary close(@PathVariable Long id,
                                            @AuthenticationPrincipal UserPrincipal principal,
                                            HttpServletRequest request) {
        return sessionService.closeSession(id, principal.getId(), IpUtils.extractClientIp(request));
    }

    @PostMapping("/sessions/{id}/cancel")
    @Operation(summary = "Cancel a scheduled or open attendance session")
    public SessionDtos.SessionSummary cancel(@PathVariable Long id,
                                             @AuthenticationPrincipal UserPrincipal principal,
                                             HttpServletRequest request) {
        return sessionService.cancelSession(id, principal.getId(), IpUtils.extractClientIp(request));
    }

    @GetMapping("/sessions/{id}/qr")
    @Operation(summary = "Get current rotating QR token, 6-digit code, and countdown")
    public SessionDtos.QrPayloadResponse getQr(@PathVariable Long id,
                                               @AuthenticationPrincipal UserPrincipal principal) {
        return sessionService.getCurrentQr(id, principal.getId());
    }

    @GetMapping("/sessions/{id}/records")
    @Operation(summary = "List attendance records for a session")
    public List<AttendanceDtos.SessionRecordItem> sessionRecords(@PathVariable Long id,
                                                                 @AuthenticationPrincipal UserPrincipal principal) {
        return facultyService.getSessionRecords(id, principal.getId());
    }

    @PutMapping("/sessions/{id}/records/{studentId}")
    @Operation(summary = "Manually override a student's attendance status with mandatory reason")
    public AttendanceDtos.SessionRecordItem override(@PathVariable Long id,
                                                     @PathVariable Long studentId,
                                                     @Valid @RequestBody AttendanceDtos.ManualOverrideRequest req,
                                                     @AuthenticationPrincipal UserPrincipal principal,
                                                     HttpServletRequest request) {
        return facultyService.overrideRecord(id, studentId, req, principal.getId(), IpUtils.extractClientIp(request));
    }
}
