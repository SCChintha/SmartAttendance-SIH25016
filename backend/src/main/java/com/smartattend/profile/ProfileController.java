package com.smartattend.profile;

import com.smartattend.common.IpUtils;
import com.smartattend.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/profile")
@Tag(name = "Profile")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping("/me")
    @Operation(summary = "Get current user's profile")
    public ProfileDtos.ProfileMeResponse getMe(@AuthenticationPrincipal UserPrincipal principal) {
        return profileService.getMyProfile(principal.getId());
    }

    @PutMapping("/student")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Create or update student profile and initial enrollments")
    public ProfileDtos.ProfileMeResponse saveStudent(@AuthenticationPrincipal UserPrincipal principal,
                                                     @Valid @RequestBody ProfileDtos.StudentProfileRequest req,
                                                     HttpServletRequest httpRequest) {
        return profileService.saveStudentProfile(principal.getId(), req, IpUtils.extractClientIp(httpRequest));
    }

    @PutMapping("/faculty")
    @PreAuthorize("hasRole('FACULTY')")
    @Operation(summary = "Create or update faculty profile and request subject mappings")
    public ProfileDtos.ProfileMeResponse saveFaculty(@AuthenticationPrincipal UserPrincipal principal,
                                                     @Valid @RequestBody ProfileDtos.FacultyProfileRequest req,
                                                     HttpServletRequest httpRequest) {
        return profileService.saveFacultyProfile(principal.getId(), req, IpUtils.extractClientIp(httpRequest));
    }
}
