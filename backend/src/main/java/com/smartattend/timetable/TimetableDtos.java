package com.smartattend.timetable;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

public final class TimetableDtos {

    private TimetableDtos() {
    }

    public record TimetableSlotRequest(
            @NotNull Long offeringId,
            @NotNull Long facultyId,
            @NotNull Long roomId,
            @NotNull @Min(1) @Max(7) Integer dayOfWeek,
            @NotNull LocalTime startTime,
            @NotNull LocalTime endTime,
            @NotNull LocalDate validFrom,
            @NotNull LocalDate validTo,
            Boolean active
    ) {
    }

    public record TimetableSlotResponse(
            Long id,
            Long offeringId,
            String subjectCode,
            String subjectName,
            Long sectionId,
            String sectionName,
            String departmentCode,
            Long facultyId,
            String facultyName,
            Long roomId,
            String roomName,
            String building,
            Integer dayOfWeek,
            LocalTime startTime,
            LocalTime endTime,
            LocalDate validFrom,
            LocalDate validTo,
            boolean active
    ) {
    }
}
