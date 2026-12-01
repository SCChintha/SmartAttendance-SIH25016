package com.smartattend.analytics;

import com.smartattend.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/student/analytics")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Student monthly attendance trend and overall percentage")
    public AnalyticsDtos.StudentAnalyticsResponse studentAnalytics(@AuthenticationPrincipal UserPrincipal principal) {
        return analyticsService.getStudentAnalytics(principal.getId());
    }

    @GetMapping("/faculty/analytics/overview")
    @PreAuthorize("hasRole('FACULTY')")
    @Operation(summary = "Faculty per-offering average attendance overview")
    public AnalyticsDtos.FacultyOverviewResponse facultyOverview(@AuthenticationPrincipal UserPrincipal principal) {
        return analyticsService.getFacultyOverview(principal.getId());
    }

    @GetMapping("/faculty/offerings/{id}/analytics")
    @PreAuthorize("hasRole('FACULTY')")
    @Operation(summary = "Detailed analytics for a faculty's approved course offering")
    public AnalyticsDtos.FacultyOfferingAnalytics facultyOfferingAnalytics(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return analyticsService.getFacultyOfferingAnalytics(principal.getId(), id);
    }

    @GetMapping("/admin/analytics/overview")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Institution-wide admin analytics overview")
    public AnalyticsDtos.AdminAnalyticsOverview adminOverview() {
        return analyticsService.getAdminOverview();
    }
}
