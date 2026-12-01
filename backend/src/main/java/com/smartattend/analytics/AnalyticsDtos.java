package com.smartattend.analytics;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class AnalyticsDtos {

    private AnalyticsDtos() {
    }

    public record MonthlyTrendPoint(String month, long attended, long conducted, BigDecimal percentage) {
    }

    public record StudentAnalyticsResponse(
            BigDecimal overallPercentage,
            List<MonthlyTrendPoint> monthlyTrend
    ) {
    }

    public record SessionTrendPoint(
            Long sessionId,
            LocalDate sessionDate,
            long presentCount,
            long totalEnrolled,
            BigDecimal percentage
    ) {
    }

    public record StudentThresholdRow(
            Long studentId,
            String rollNumber,
            String studentName,
            long attended,
            long conducted,
            long absentCount,
            BigDecimal percentage
    ) {
    }

    public record FacultyOfferingAnalytics(
            Long offeringId,
            String subjectCode,
            String subjectName,
            String sectionName,
            BigDecimal averageAttendance,
            long closedSessionCount,
            List<SessionTrendPoint> sessionTrend,
            List<StudentThresholdRow> belowThresholdStudents,
            List<StudentThresholdRow> mostAbsentStudents
    ) {
    }

    public record FacultyOfferingAverage(
            Long offeringId,
            String subjectCode,
            String subjectName,
            String sectionName,
            BigDecimal averageAttendance,
            long closedSessions
    ) {
    }

    public record FacultyOverviewResponse(
            List<FacultyOfferingAverage> offeringAverages
    ) {
    }

    public record DepartmentSectionComparison(
            String departmentCode,
            String sectionName,
            long attended,
            long conducted,
            BigDecimal percentage,
            long shortageStudentCount
    ) {
    }

    public record DayHeatmapPoint(
            int dayOfWeek,
            String dayName,
            long attended,
            long conducted,
            BigDecimal percentage
    ) {
    }

    public record DailyTrendPoint(
            LocalDate date,
            long attended,
            long conducted,
            BigDecimal percentage
    ) {
    }

    public record FlaggedAttemptItem(
            Long sequenceNo,
            String action,
            Long actorUserId,
            String actorEmail,
            String entityId,
            String detailsJson,
            String ipAddress,
            String occurredAt
    ) {
    }

    public record AdminAnalyticsOverview(
            BigDecimal overallAttendancePercent,
            long totalSessionsClosed,
            long totalStudents,
            long totalFaculty,
            long totalShortageCount,
            List<DepartmentSectionComparison> sectionComparisons,
            List<DayHeatmapPoint> dayHeatmap,
            List<DailyTrendPoint> dailyTrend,
            List<FlaggedAttemptItem> flaggedProxyAttempts
    ) {
    }
}
