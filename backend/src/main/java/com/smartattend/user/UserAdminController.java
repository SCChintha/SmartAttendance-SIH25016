package com.smartattend.user;

import com.smartattend.common.IpUtils;
import com.smartattend.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin User Management")
public class UserAdminController {

    private final UserAdminService userAdminService;

    public UserAdminController(UserAdminService userAdminService) {
        this.userAdminService = userAdminService;
    }

    @GetMapping
    @Operation(summary = "List users with optional role, status, and search filters")
    public Page<UserDtos.UserListItem> listUsers(@RequestParam(required = false) Role role,
                                                 @RequestParam(required = false) UserStatus status,
                                                 @RequestParam(required = false) String q,
                                                 @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return userAdminService.listUsers(role, status, q, pageable);
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "Enable or disable a user account")
    public UserDtos.UserListItem updateStatus(@PathVariable Long id,
                                              @Valid @RequestBody UserDtos.UpdateUserStatusRequest req,
                                              @AuthenticationPrincipal UserPrincipal principal,
                                              HttpServletRequest request) {
        return userAdminService.updateStatus(id, req.status(), principal.getId(), IpUtils.extractClientIp(request));
    }

    @PostMapping("/{id}/enable")
    @Operation(summary = "Enable a user account")
    public UserDtos.UserListItem enable(@PathVariable Long id,
                                        @AuthenticationPrincipal UserPrincipal principal,
                                        HttpServletRequest request) {
        return userAdminService.updateStatus(id, UserStatus.ACTIVE, principal.getId(), IpUtils.extractClientIp(request));
    }

    @PostMapping("/{id}/disable")
    @Operation(summary = "Disable a user account")
    public UserDtos.UserListItem disable(@PathVariable Long id,
                                         @AuthenticationPrincipal UserPrincipal principal,
                                         HttpServletRequest request) {
        return userAdminService.updateStatus(id, UserStatus.DISABLED, principal.getId(), IpUtils.extractClientIp(request));
    }

    @PostMapping("/admins")
    @Operation(summary = "Create an additional administrator account")
    public ResponseEntity<UserDtos.UserListItem> createAdmin(@Valid @RequestBody UserDtos.CreateAdminRequest req,
                                                             @AuthenticationPrincipal UserPrincipal principal,
                                                             HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(userAdminService.createAdmin(req, principal.getId(), IpUtils.extractClientIp(request)));
    }
}
