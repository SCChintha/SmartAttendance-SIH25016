package com.smartattend.attendance;

import com.smartattend.common.IpUtils;
import com.smartattend.profile.FacultyMappingStatus;
import com.smartattend.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin Approvals & Devices")
public class AdminApprovalController {

    private final FacultyAttendanceService facultyService;

    public AdminApprovalController(FacultyAttendanceService facultyService) {
        this.facultyService = facultyService;
    }

    @GetMapping("/mappings")
    @Operation(summary = "List faculty mapping requests")
    public Page<AttendanceDtos.FacultyMappingDto> listMappings(
            @RequestParam(required = false) FacultyMappingStatus status,
            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return facultyService.listAdminMappings(status, pageable);
    }

    @PutMapping("/mappings/{id}/decision")
    @Operation(summary = "Approve or reject a faculty mapping request")
    public AttendanceDtos.FacultyMappingDto decideMapping(
            @PathVariable Long id,
            @Valid @RequestBody AttendanceDtos.FacultyMappingDecisionRequest req,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest request) {
        return facultyService.decideMapping(id, req.decision(), principal.getId(), IpUtils.extractClientIp(request));
    }

    @PostMapping("/devices/{studentId}/reset")
    @Operation(summary = "Reset active registered device for a student")
    public ResponseEntity<Void> resetDevicePost(@PathVariable Long studentId,
                                                @AuthenticationPrincipal UserPrincipal principal,
                                                HttpServletRequest request) {
        facultyService.resetStudentDevice(studentId, principal.getId(), IpUtils.extractClientIp(request));
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/devices/{studentId}/reset")
    @Operation(summary = "Reset active registered device for a student")
    public ResponseEntity<Void> resetDevicePut(@PathVariable Long studentId,
                                               @AuthenticationPrincipal UserPrincipal principal,
                                               HttpServletRequest request) {
        facultyService.resetStudentDevice(studentId, principal.getId(), IpUtils.extractClientIp(request));
        return ResponseEntity.noContent().build();
    }
}
