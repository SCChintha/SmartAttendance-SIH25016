package com.smartattend.audit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.smartattend.common.HashUtils;
import com.smartattend.user.User;
import com.smartattend.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.locks.ReentrantLock;

@Service
public class AuditService {

    public static final String GENESIS_PREV_HASH = "0".repeat(64);

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;
    private final ObjectMapper canonicalMapper;
    private final ReentrantLock chainLock = new ReentrantLock();

    public AuditService(AuditLogRepository auditLogRepository,
            UserRepository userRepository,
            ObjectMapper objectMapper) {
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
        this.canonicalMapper = objectMapper.copy()
                .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public AuditLog log(Long actorUserId,
            String actorRole,
            String action,
            String entityType,
            String entityId,
            Map<String, Object> details,
            String ipAddress) {
        chainLock.lock();
        try {
            var latestOpt = auditLogRepository.findTopByOrderBySequenceNoDesc();
            long nextSeq = latestOpt.map(a -> a.getSequenceNo() + 1L).orElse(1L);
            String prevHash = latestOpt.map(AuditLog::getRecordHash).orElse(GENESIS_PREV_HASH);

            Instant occurredAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);
            String canonicalJson = toCanonicalJson(details == null ? Map.of() : details);
            String recordHash = computeRecordHash(
                    prevHash, nextSeq, actorUserId, action, entityType, entityId, canonicalJson, occurredAt);

            AuditLog entry = new AuditLog();
            entry.setSequenceNo(nextSeq);
            if (actorUserId != null) {
                User actor = userRepository.getReferenceById(actorUserId);
                entry.setActorUser(actor);
            }
            entry.setActorRole(actorRole);
            entry.setAction(action);
            entry.setEntityType(entityType);
            entry.setEntityId(entityId);
            entry.setDetailsJson(canonicalJson);
            entry.setIpAddress(ipAddress);
            entry.setOccurredAt(occurredAt);
            entry.setPrevHash(prevHash);
            entry.setRecordHash(recordHash);

            return auditLogRepository.save(entry);
        } finally {
            chainLock.unlock();
        }
    }

    @Transactional(readOnly = true)
    public Page<AuditDtos.AuditLogResponse> listLogs(String action, Pageable pageable) {
        Page<AuditLog> page = (action == null || action.isBlank())
                ? auditLogRepository.findAllByOrderBySequenceNoDesc(pageable)
                : auditLogRepository.findByActionOrderBySequenceNoDesc(action.trim(), pageable);
        return page.map(this::toDto);
    }

    @Transactional(readOnly = true)
    public AuditDtos.AuditVerifyResponse verifyChain() {
        List<AuditLog> logs = auditLogRepository.findAllByOrderBySequenceNoAsc();
        if (logs.isEmpty()) {
            return new AuditDtos.AuditVerifyResponse(true, 0L, null, "Audit log is empty (chain valid)");
        }

        String expectedPrevHash = GENESIS_PREV_HASH;
        long expectedSeq = 1L;

        for (AuditLog entry : logs) {
            if (!Long.valueOf(expectedSeq).equals(entry.getSequenceNo())) {
                return new AuditDtos.AuditVerifyResponse(
                        false, logs.size(), entry.getSequenceNo(),
                        "Sequence gap or mismatch at sequence_no=" + entry.getSequenceNo());
            }
            if (!expectedPrevHash.equals(entry.getPrevHash())) {
                return new AuditDtos.AuditVerifyResponse(
                        false, logs.size(), entry.getSequenceNo(),
                        "Previous hash mismatch at sequence_no=" + entry.getSequenceNo());
            }
            Long actorId = entry.getActorUser() != null ? entry.getActorUser().getId() : null;
            String canonicalJson = canonicalizeStoredJson(entry.getDetailsJson());
            String recomputed = computeRecordHash(
                    entry.getPrevHash(),
                    entry.getSequenceNo(),
                    actorId,
                    entry.getAction(),
                    entry.getEntityType(),
                    entry.getEntityId(),
                    canonicalJson,
                    entry.getOccurredAt());
            if (!recomputed.equals(entry.getRecordHash())) {
                return new AuditDtos.AuditVerifyResponse(
                        false, logs.size(), entry.getSequenceNo(),
                        "Record hash mismatch at sequence_no=" + entry.getSequenceNo());
            }
            expectedPrevHash = entry.getRecordHash();
            expectedSeq++;
        }

        return new AuditDtos.AuditVerifyResponse(
                true, logs.size(), null, "Verified " + logs.size() + " audit records; chain intact");
    }

    public String computeRecordHash(String prevHash,
            Long sequenceNo,
            Long actorUserId,
            String action,
            String entityType,
            String entityId,
            String canonicalDetailsJson,
            Instant occurredAt) {
        String actorPart = actorUserId != null ? String.valueOf(actorUserId) : "";
        String occurredPart = occurredAt.truncatedTo(ChronoUnit.MILLIS).toString();
        String payload = prevHash
                + sequenceNo
                + actorPart
                + action
                + entityType
                + entityId
                + canonicalDetailsJson
                + occurredPart;
        return HashUtils.sha256Hex(payload);
    }

    public String toCanonicalJson(Map<String, Object> details) {
        try {
            JsonNode tree = canonicalMapper.valueToTree(details);
            return canonicalMapper.writeValueAsString(sortJsonNode(tree));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize audit details", e);
        }
    }

    public String canonicalizeStoredJson(String rawJson) {
        try {
            JsonNode tree = canonicalMapper.readTree(rawJson == null ? "{}" : rawJson);
            return canonicalMapper.writeValueAsString(sortJsonNode(tree));
        } catch (JsonProcessingException e) {
            return rawJson == null ? "{}" : rawJson;
        }
    }

    private JsonNode sortJsonNode(JsonNode node) {
        if (node == null || node.isNull()) {
            return node;
        }
        if (node.isObject()) {
            ObjectNode sorted = canonicalMapper.createObjectNode();
            TreeMap<String, JsonNode> fields = new TreeMap<>();
            node.fields().forEachRemaining(entry -> fields.put(entry.getKey(), sortJsonNode(entry.getValue())));
            fields.forEach(sorted::set);
            return sorted;
        }
        if (node.isArray()) {
            ArrayNode arr = canonicalMapper.createArrayNode();
            for (JsonNode item : node) {
                arr.add(sortJsonNode(item));
            }
            return arr;
        }
        return node;
    }

    private AuditDtos.AuditLogResponse toDto(AuditLog entry) {
        Long actorId = entry.getActorUser() != null ? entry.getActorUser().getId() : null;
        String actorEmail = entry.getActorUser() != null ? entry.getActorUser().getEmail() : null;
        return new AuditDtos.AuditLogResponse(
                entry.getId(),
                entry.getSequenceNo(),
                actorId,
                actorEmail,
                entry.getActorRole(),
                entry.getAction(),
                entry.getEntityType(),
                entry.getEntityId(),
                entry.getDetailsJson(),
                entry.getIpAddress(),
                entry.getOccurredAt(),
                entry.getPrevHash(),
                entry.getRecordHash());
    }
}
