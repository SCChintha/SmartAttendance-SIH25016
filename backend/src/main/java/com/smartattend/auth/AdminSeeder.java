package com.smartattend.auth;

import com.smartattend.audit.AuditService;
import com.smartattend.config.AppProperties;
import com.smartattend.user.Role;
import com.smartattend.user.User;
import com.smartattend.user.UserRepository;
import com.smartattend.user.UserStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Map;

@Component
@Order(1)
public class AdminSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;
    private final AuditService auditService;

    public AdminSeeder(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       AppProperties properties,
                       AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String email = properties.getSecurity().getAdminEmail();
        String password = properties.getSecurity().getAdminPassword();
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            return;
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            return;
        }
        User admin = new User();
        admin.setEmail(normalizedEmail);
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setFullName(properties.getSecurity().getAdminName() != null
                ? properties.getSecurity().getAdminName().trim()
                : "System Administrator");
        admin.setRole(Role.ADMIN);
        admin.setStatus(UserStatus.ACTIVE);
        admin = userRepository.save(admin);

        auditService.log(
                admin.getId(),
                Role.ADMIN.name(),
                "ADMIN_SEEDED",
                "USER",
                String.valueOf(admin.getId()),
                Map.of("email", admin.getEmail()),
                "127.0.0.1"
        );
        log.info("Seeded initial ADMIN account: {}", admin.getEmail());
    }
}
