package com.smartattend.catalog;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class CatalogDtos {

    private CatalogDtos() {
    }

    public record DepartmentRequest(
            @NotBlank @Size(max = 10) String code,
            @NotBlank @Size(max = 120) String name
    ) {
    }

    public record DepartmentResponse(Long id, String code, String name) {
    }

    public record TermRequest(
            @NotBlank @Size(max = 60) String name,
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate,
            boolean current
    ) {
    }

    public record TermResponse(Long id, String name, LocalDate startDate, LocalDate endDate, boolean current) {
    }

    public record SectionRequest(
            @NotNull Long departmentId,
            @NotBlank @Size(max = 20) String name,
            @NotNull @Min(1) @Max(6) Integer year,
            @NotNull Long termId
    ) {
    }

    public record SectionResponse(
            Long id,
            Long departmentId,
            String departmentCode,
            String name,
            Integer year,
            Long termId,
            String termName
    ) {
    }

    public record SubjectRequest(
            @NotBlank @Size(max = 20) String code,
            @NotBlank @Size(max = 150) String name,
            @NotNull Long departmentId,
            @NotNull @Min(1) @Max(10) Integer credits
    ) {
    }

    public record SubjectResponse(
            Long id,
            String code,
            String name,
            Long departmentId,
            String departmentCode,
            Integer credits
    ) {
    }

    public record RoomRequest(
            @NotBlank @Size(max = 60) String name,
            @NotBlank @Size(max = 60) String building,
            @DecimalMin("-90.0") @DecimalMax("90.0") BigDecimal latitude,
            @DecimalMin("-180.0") @DecimalMax("180.0") BigDecimal longitude,
            @Min(10) @Max(5000) Integer geofenceRadiusM
    ) {
    }

    public record RoomResponse(
            Long id,
            String name,
            String building,
            BigDecimal latitude,
            BigDecimal longitude,
            Integer geofenceRadiusM
    ) {
    }

    public record OfferingRequest(
            @NotNull Long subjectId,
            @NotNull Long sectionId,
            @NotNull Long termId
    ) {
    }

    public record OfferingResponse(
            Long id,
            Long subjectId,
            String subjectCode,
            String subjectName,
            Integer credits,
            Long sectionId,
            String sectionName,
            Integer year,
            Long departmentId,
            String departmentCode,
            Long termId,
            String termName
    ) {
    }
}
