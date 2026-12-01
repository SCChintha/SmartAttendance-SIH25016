package com.smartattend.auth;

import com.smartattend.common.IpUtils;
import com.smartattend.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/signup")
    @Operation(summary = "Register a new student or faculty user")
    public ResponseEntity<AuthDtos.AuthResponse> signup(@Valid @RequestBody AuthDtos.SignupRequest req,
                                                        HttpServletRequest httpRequest) {
        String ua = httpRequest.getHeader(HttpHeaders.USER_AGENT);
        String ip = IpUtils.extractClientIp(httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.signup(req, ua, ip));
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate with email and password")
    public AuthDtos.AuthResponse login(@Valid @RequestBody AuthDtos.LoginRequest req,
                                       HttpServletRequest httpRequest) {
        String ua = httpRequest.getHeader(HttpHeaders.USER_AGENT);
        String ip = IpUtils.extractClientIp(httpRequest);
        return authService.login(req, ua, ip);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate refresh token and issue a new access token")
    public AuthDtos.AuthResponse refresh(@Valid @RequestBody AuthDtos.RefreshRequest req,
                                         HttpServletRequest httpRequest) {
        String ua = httpRequest.getHeader(HttpHeaders.USER_AGENT);
        String ip = IpUtils.extractClientIp(httpRequest);
        return authService.refresh(req, ua, ip);
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke refresh tokens")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal UserPrincipal principal,
                                       @RequestBody(required = false) AuthDtos.LogoutRequest req) {
        Long userId = principal != null ? principal.getId() : null;
        authService.logout(userId, req);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @Operation(summary = "Get current authenticated user")
    public AuthDtos.UserSummary me(@AuthenticationPrincipal UserPrincipal principal) {
        return authService.me(principal.getId());
    }
}
