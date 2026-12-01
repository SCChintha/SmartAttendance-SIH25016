package com.smartattend.profile;

import com.smartattend.user.Role;
import com.smartattend.user.UserStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class ProfileDtos {

    private ProfileDtos() {
    }

    public record StudentProfileRequest(
            @NotBlank @Size(max = 30) String rollNumber,
            @NotNull Long departmentId,
            @NotNull Long sectionId,
            @NotNull @Min(1) @Max(6) Integer year,
            @NotBlank @Size(max = 20) String phone,
            List<Long> offeringIds
    ) {
    }

    public record FacultyProfileRequest(
            @NotBlank @Size(max = 30) String employeeId,
            @NotNull Long departmentId,
            @NotBlank @Size(max = 60) String designation,
            @NotBlank @Size(max = 20) String phone,
            List<Long> offeringIds
    ) {
    }

    public record StudentProfileInfo(
            Long id,
            String rollNumber,
            Long departmentId,
            String departmentCode,
            String departmentName,
            Long sectionId,
            String sectionName,
            Integer year,
            String phone
    ) {
    }

    public record FacultyProfileInfo(
            Long id,
            String employeeId,
            Long departmentId,
            String departmentCode,
            String departmentName,
            String designation,
            String phone
    ) {
    }

    public record ProfileMeResponse(
            Long userId,
            String email,
            String fullName,
            Role role,
            UserStatus status,
            StudentProfileInfo studentProfile,
            FacultyProfileInfo facultyProfile
    ) {
    }
}
