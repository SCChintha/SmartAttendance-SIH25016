package com.smartattend.user;

import com.smartattend.audit.AuditService;
import com.smartattend.common.exception.ApiException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Map;

@Service
public class UserAdminService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public UserAdminService(UserRepository userRepository,
                            RefreshTokenRepository refreshTokenRepository,
                            PasswordEncoder passwordEncoder,
                            AuditService auditService) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Page<UserDtos.UserListItem> listUsers(Role role, UserStatus status, String q, Pageable pageable) {
        String query = (q != null && !q.isBlank()) ? q.trim() : null;
        return userRepository.search(role, status, query, pageable).map(this::toListItem);
    }

    @Transactional
    public UserDtos.UserListItem updateStatus(Long targetUserId,
                                              UserStatus newStatus,
                                              Long actorUserId,
                                              String ipAddress) {
        if (newStatus == UserStatus.PENDING_PROFILE) {
            throw ApiException.badRequest("INVALID_STATUS_TRANSITION", "Cannot manually set status to PENDING_PROFILE");
        }
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
        if (target.getId().equals(actorUserId) && newStatus == UserStatus.DISABLED) {
            throw ApiException.badRequest("SELF_DISABLE_FORBIDDEN", "Administrator cannot disable their own account");
        }

        UserStatus previous = target.getStatus();
        target.setStatus(newStatus);
        if (newStatus == UserStatus.ACTIVE) {
            target.setFailedLoginCount(0);
            target.setLockedUntil(null);
        }
        userRepository.save(target);

        if (newStatus == UserStatus.DISABLED) {
            refreshTokenRepository.revokeAllActiveForUser(target.getId());
        }

        String action = newStatus == UserStatus.DISABLED ? "USER_DISABLED" : "USER_ENABLED";
        auditService.log(
                actorUserId,
                Role.ADMIN.name(),
                action,
                "USER",
                String.valueOf(target.getId()),
                Map.of("previousStatus", previous.name(), "newStatus", newStatus.name(), "email", target.getEmail()),
                ipAddress
        );

        return toListItem(target);
    }

    @Transactional
    public UserDtos.UserListItem createAdmin(UserDtos.CreateAdminRequest req,
                                             Long actorUserId,
                                             String ipAddress) {
        String normalizedEmail = req.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw ApiException.conflict("EMAIL_EXISTS", "An account with this email already exists");
        }

        User admin = new User();
        admin.setEmail(normalizedEmail);
        admin.setPasswordHash(passwordEncoder.encode(req.password()));
        admin.setFullName(req.fullName().trim());
        admin.setRole(Role.ADMIN);
        admin.setStatus(UserStatus.ACTIVE);
        admin = userRepository.save(admin);

        auditService.log(
                actorUserId,
                Role.ADMIN.name(),
                "ADMIN_CREATED",
                "USER",
                String.valueOf(admin.getId()),
                Map.of("email", admin.getEmail()),
                ipAddress
        );

        return toListItem(admin);
    }

    private UserDtos.UserListItem toListItem(User user) {
        return new UserDtos.UserListItem(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                user.getStatus(),
                user.getFailedLoginCount(),
                user.getLockedUntil(),
                user.getLastLoginAt(),
                user.getCreatedAt()
        );
    }
}
