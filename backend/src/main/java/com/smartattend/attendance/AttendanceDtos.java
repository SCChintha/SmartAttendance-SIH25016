package com.smartattend.attendance;

import com.smartattend.catalog.CatalogDtos;
import com.smartattend.profile.FacultyMappingStatus;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class AttendanceDtos {

    private AttendanceDtos() {
    }

    public record EnrollmentRequest(@NotNull Long offeringId) {
    }

    public record MarkAttendanceRequest(
            @NotNull Long sessionId,
            @NotBlank String token,
            @NotBlank @Size(max = 128) String deviceId,
            @DecimalMin("-90.0") @DecimalMax("90.0") BigDecimal latitude,
            @DecimalMin("-180.0") @DecimalMax("180.0") BigDecimal longitude
    ) {
    }

    public record MarkAttendanceResponse(
            Long recordId,
            Long sessionId,
            AttendanceStatus status,
            AttendanceMethod method,
            VerificationResult verificationResult,
            Instant markedAt,
            Integer distanceMeters
    ) {
    }

    public record OfferingAttendanceSummary(
            Long offeringId,
            String subjectCode,
            String subjectName,
            String sectionName,
            long attendedCount,
            long conductedCount,
            long excusedCount,
            long cancelledCount,
            BigDecimal percentage,
            boolean shortage,
            int classesNeeded
    ) {
    }

    public record StudentAttendanceSummaryResponse(
            int minAttendancePercent,
            long totalAttended,
            long totalConducted,
            BigDecimal overallPercentage,
            List<OfferingAttendanceSummary> offerings
    ) {
    }

    public record StudentHistoryItem(
            Long recordId,
            Long sessionId,
            LocalDate sessionDate,
            String roomName,
            AttendanceStatus status,
            AttendanceMethod method,
            Instant markedAt,
            VerificationResult verificationResult,
            String remarks
    ) {
    }

    public record StudentAlertDto(
            Long id,
            Long offeringId,
            String subjectCode,
            String subjectName,
            AlertType type,
            BigDecimal percentage,
            Integer streakCount,
            boolean acknowledged,
            Instant createdAt
    ) {
    }

    public record FacultyMappingRequest(@NotNull Long offeringId) {
    }

    public record FacultyMappingDecisionRequest(@NotNull FacultyMappingStatus decision) {
    }

    public record FacultyMappingDto(
            Long id,
            Long facultyId,
            String employeeId,
            String facultyName,
            String facultyEmail,
            CatalogDtos.OfferingResponse offering,
            FacultyMappingStatus status,
            Instant reviewedAt
    ) {
    }

    public record SessionRecordItem(
            Long recordId,
            Long studentId,
            String rollNumber,
            String studentName,
            AttendanceStatus status,
            AttendanceMethod method,
            Instant markedAt,
            VerificationResult verificationResult,
            Integer distanceMeters,
            String remarks,
            String markedByName
    ) {
    }

    public record ManualOverrideRequest(
            @NotNull AttendanceStatus status,
            @NotBlank @Size(min = 10, max = 255, message = "Override reason must be at least 10 characters") String reason
    ) {
    }
}
