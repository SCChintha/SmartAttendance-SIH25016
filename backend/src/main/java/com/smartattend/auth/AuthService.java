package com.smartattend.auth;

import com.smartattend.audit.AuditService;
import com.smartattend.common.HashUtils;
import com.smartattend.common.exception.ApiException;
import com.smartattend.config.AppProperties;
import com.smartattend.security.JwtService;
import com.smartattend.user.RefreshToken;
import com.smartattend.user.RefreshTokenRepository;
import com.smartattend.user.Role;
import com.smartattend.user.User;
import com.smartattend.user.UserRepository;
import com.smartattend.user.UserStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Map;

@Service
public class AuthService {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long LOCKOUT_MINUTES = 15;

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AppProperties properties;
    private final AuditService auditService;

    public AuthService(UserRepository userRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       AppProperties properties,
                       AuditService auditService) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.properties = properties;
        this.auditService = auditService;
    }

    @Transactional
    public AuthDtos.AuthResponse signup(AuthDtos.SignupRequest req, String userAgent, String ipAddress) {
        if (req.role() == Role.ADMIN) {
            throw ApiException.forbidden("ADMIN_SIGNUP_FORBIDDEN", "Public signup is only allowed for STUDENT or FACULTY");
        }
        String normalizedEmail = req.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw ApiException.conflict("EMAIL_EXISTS", "An account with this email already exists");
        }

        User user = new User();
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setFullName(req.fullName().trim());
        user.setRole(req.role());
        user.setStatus(UserStatus.PENDING_PROFILE);
        user = userRepository.save(user);

        auditService.log(
                user.getId(),
                user.getRole().name(),
                "SIGNUP",
                "USER",
                String.valueOf(user.getId()),
                Map.of("email", user.getEmail(), "role", user.getRole().name()),
                ipAddress
        );

        return issueTokens(user, userAgent, ipAddress);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest req, String userAgent, String ipAddress) {
        String normalizedEmail = req.email().trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail).orElse(null);
        if (user == null) {
            auditService.log(
                    null,
                    "ANONYMOUS",
                    "LOGIN_FAILED",
                    "USER",
                    normalizedEmail,
                    Map.of("reason", "USER_NOT_FOUND", "email", normalizedEmail),
                    ipAddress
            );
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "Invalid email or password");
        }

        if (user.getStatus() == UserStatus.DISABLED) {
            auditService.log(
                    user.getId(),
                    user.getRole().name(),
                    "LOGIN_FAILED",
                    "USER",
                    String.valueOf(user.getId()),
                    Map.of("reason", "ACCOUNT_DISABLED"),
                    ipAddress
            );
            throw ApiException.forbidden("ACCOUNT_DISABLED", "Your account has been disabled by an administrator");
        }

        Instant now = Instant.now();
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            auditService.log(
                    user.getId(),
                    user.getRole().name(),
                    "LOGIN_FAILED",
                    "USER",
                    String.valueOf(user.getId()),
                    Map.of("reason", "ACCOUNT_LOCKED", "lockedUntil", user.getLockedUntil().toString()),
                    ipAddress
            );
            throw ApiException.locked("ACCOUNT_LOCKED", "Account temporarily locked due to failed login attempts");
        }

        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            int attempts = user.getFailedLoginCount() + 1;
            user.setFailedLoginCount(attempts);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                user.setLockedUntil(now.plus(LOCKOUT_MINUTES, ChronoUnit.MINUTES));
            }
            userRepository.save(user);

            auditService.log(
                    user.getId(),
                    user.getRole().name(),
                    "LOGIN_FAILED",
                    "USER",
                    String.valueOf(user.getId()),
                    Map.of("reason", "BAD_PASSWORD", "failedAttempts", attempts),
                    ipAddress
            );
            if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
                throw ApiException.locked("ACCOUNT_LOCKED", "Too many failed attempts; account locked for 15 minutes");
            }
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "Invalid email or password");
        }

        user.setFailedLoginCount(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(now);
        userRepository.save(user);

        auditService.log(
                user.getId(),
                user.getRole().name(),
                "LOGIN_SUCCESS",
                "USER",
                String.valueOf(user.getId()),
                Map.of("email", user.getEmail()),
                ipAddress
        );

        return issueTokens(user, userAgent, ipAddress);
    }

    @Transactional
    public AuthDtos.AuthResponse refresh(AuthDtos.RefreshRequest req, String userAgent, String ipAddress) {
        String hash = HashUtils.sha256Hex(req.refreshToken().trim());
        RefreshToken existing = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> ApiException.unauthorized("INVALID_REFRESH_TOKEN", "Refresh token is invalid"));

        if (existing.isRevoked() || existing.getExpiresAt().isBefore(Instant.now())) {
            throw ApiException.unauthorized("EXPIRED_REFRESH_TOKEN", "Refresh token has expired or been revoked");
        }

        User user = existing.getUser();
        if (user.getStatus() == UserStatus.DISABLED) {
            throw ApiException.forbidden("ACCOUNT_DISABLED", "Your account has been disabled");
        }

        existing.setRevoked(true);
        refreshTokenRepository.save(existing);

        return issueTokens(user, userAgent, ipAddress);
    }

    @Transactional
    public void logout(Long currentUserId, AuthDtos.LogoutRequest req) {
        if (req != null && req.refreshToken() != null && !req.refreshToken().isBlank()) {
            String hash = HashUtils.sha256Hex(req.refreshToken().trim());
            refreshTokenRepository.findByTokenHash(hash).ifPresent(rt -> {
                rt.setRevoked(true);
                refreshTokenRepository.save(rt);
            });
        }
        if (currentUserId != null) {
            refreshTokenRepository.revokeAllActiveForUser(currentUserId);
        }
    }

    @Transactional(readOnly = true)
    public AuthDtos.UserSummary me(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
        return toSummary(user);
    }

    private AuthDtos.AuthResponse issueTokens(User user, String userAgent, String ipAddress) {
        String accessToken = jwtService.generateAccessToken(user);
        String rawRefreshToken = HashUtils.randomToken(48);

        RefreshToken rt = new RefreshToken();
        rt.setUser(user);
        rt.setTokenHash(HashUtils.sha256Hex(rawRefreshToken));
        rt.setExpiresAt(Instant.now().plus(properties.getSecurity().getRefreshTokenDays(), ChronoUnit.DAYS));
        rt.setRevoked(false);
        rt.setUserAgent(userAgent != null && userAgent.length() > 255 ? userAgent.substring(0, 255) : userAgent);
        rt.setIpAddress(ipAddress);
        refreshTokenRepository.save(rt);

        return new AuthDtos.AuthResponse(
                accessToken,
                rawRefreshToken,
                "Bearer",
                properties.getSecurity().getAccessTokenMinutes() * 60L,
                toSummary(user)
        );
    }

    public static AuthDtos.UserSummary toSummary(User user) {
        return new AuthDtos.UserSummary(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                user.getStatus(),
                user.getLastLoginAt()
        );
    }
}
