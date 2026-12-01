package com.smartattend.audit;

import java.time.Instant;

public final class AuditDtos {

    private AuditDtos() {
    }

    public record AuditLogResponse(
            Long id,
            Long sequenceNo,
            Long actorUserId,
            String actorEmail,
            String actorRole,
            String action,
            String entityType,
            String entityId,
            String detailsJson,
            String ipAddress,
            Instant occurredAt,
            String prevHash,
            String recordHash
    ) {
    }

    public record AuditVerifyResponse(
            boolean valid,
            long totalRecords,
            Long firstBrokenSequenceNo,
            String message
    ) {
    }
}
