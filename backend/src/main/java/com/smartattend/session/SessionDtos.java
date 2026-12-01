package com.smartattend.session;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

public final class SessionDtos {

    private SessionDtos() {
    }

    public record SessionSummary(
            Long id,
            Long slotId,
            Long offeringId,
            String subjectCode,
            String subjectName,
            String sectionName,
            String departmentCode,
            String facultyName,
            String roomName,
            String building,
            LocalDate sessionDate,
            LocalTime startTime,
            LocalTime endTime,
            SessionStatus status,
            Instant openedAt,
            Instant closesAt,
            Instant closedAt,
            int rotationSeconds,
            int lateAfterMinutes,
            long presentCount,
            long totalEnrolled
    ) {
    }

    public record QrPayloadResponse(
            Long sessionId,
            String token,
            String code6Digit,
            long windowIndex,
            int rotationSeconds,
            int secondsRemaining,
            Instant closesAt
    ) {
    }
}
