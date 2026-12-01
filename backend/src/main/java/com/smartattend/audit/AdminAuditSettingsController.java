package com.smartattend.audit;

import com.smartattend.common.IpUtils;
import com.smartattend.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin Settings & Audit")
public class AdminAuditSettingsController {

    private final SettingsService settingsService;
    private final AuditService auditService;

    public AdminAuditSettingsController(SettingsService settingsService, AuditService auditService) {
        this.settingsService = settingsService;
        this.auditService = auditService;
    }

    @GetMapping("/settings")
    @Operation(summary = "Get global system settings")
    public SettingsService.SystemSettingsDto getSettings() {
        return settingsService.getSettings();
    }

    @PutMapping("/settings")
    @Operation(summary = "Update global system settings")
    public SettingsService.SystemSettingsDto updateSettings(@Valid @RequestBody SettingsService.SystemSettingsDto req,
                                                            @AuthenticationPrincipal UserPrincipal principal,
                                                            HttpServletRequest request) {
        return settingsService.updateSettings(req, principal.getId(), IpUtils.extractClientIp(request));
    }

    @GetMapping("/audit")
    @Operation(summary = "List tamper-evident audit logs")
    public Page<AuditDtos.AuditLogResponse> listAuditLogs(@RequestParam(required = false) String action,
                                                          @PageableDefault(size = 25) Pageable pageable) {
        return auditService.listLogs(action, pageable);
    }

    @GetMapping("/audit/verify")
    @Operation(summary = "Verify SHA-256 audit log hash chain integrity")
    public AuditDtos.AuditVerifyResponse verifyAuditChain() {
        return auditService.verifyChain();
    }
}
