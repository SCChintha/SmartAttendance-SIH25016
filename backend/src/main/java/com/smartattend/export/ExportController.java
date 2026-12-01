package com.smartattend.export;

import com.smartattend.common.IpUtils;
import com.smartattend.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/export")
@Tag(name = "Exports")
public class ExportController {

    private final ExportService exportService;

    public ExportController(ExportService exportService) {
        this.exportService = exportService;
    }

    @GetMapping("/attendance")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACULTY')")
    @Operation(summary = "Export offering attendance records as CSV or XLSX")
    public ResponseEntity<byte[]> exportAttendance(
            @RequestParam Long offeringId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "csv") String format,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest request) {
        ExportService.ExportFile file = exportService.exportOfferingAttendance(
                offeringId, from, to, format, principal.getId(), principal.getRole(), IpUtils.extractClientIp(request));
        return toResponse(file);
    }

    @GetMapping("/student/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'STUDENT')")
    @Operation(summary = "Export a student's attendance summary as CSV or XLSX")
    public ResponseEntity<byte[]> exportStudent(
            @PathVariable Long id,
            @RequestParam(defaultValue = "csv") String format,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest request) {
        ExportService.ExportFile file = exportService.exportStudentAttendance(
                id, format, principal.getId(), principal.getRole(), IpUtils.extractClientIp(request));
        return toResponse(file);
    }

    @GetMapping("/shortage")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACULTY')")
    @Operation(summary = "Export attendance shortage report as CSV or XLSX")
    public ResponseEntity<byte[]> exportShortage(
            @RequestParam(required = false) Integer threshold,
            @RequestParam(defaultValue = "csv") String format,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest request) {
        ExportService.ExportFile file = exportService.exportShortageReport(
                threshold, format, principal.getId(), principal.getRole(), IpUtils.extractClientIp(request));
        return toResponse(file);
    }

    private ResponseEntity<byte[]> toResponse(ExportService.ExportFile file) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + file.filename() + "\"")
                .contentType(MediaType.parseMediaType(file.contentType()))
                .body(file.bytes());
    }
}
