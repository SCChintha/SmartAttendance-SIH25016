package com.smartattend.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class UserDtos {

    private UserDtos() {
    }

    public record UserListItem(
            Long id,
            String email,
            String fullName,
            Role role,
            UserStatus status,
            int failedLoginCount,
            Instant lockedUntil,
            Instant lastLoginAt,
            Instant createdAt
    ) {
    }

    public record UpdateUserStatusRequest(
            @NotNull UserStatus status
    ) {
    }

    public record CreateAdminRequest(
            @NotBlank @Email @Size(max = 190) String email,
            @NotBlank
            @Size(min = 8, max = 72)
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "Password must contain at least one letter and one digit")
            String password,
            @NotBlank @Size(min = 2, max = 120) String fullName
    ) {
    }
}
