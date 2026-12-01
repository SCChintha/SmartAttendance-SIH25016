package com.smartattend.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Append-only repository for tamper-evident audit logs.
 * Intentionally extends {@link Repository} with NO update or delete methods.
 */
public interface AuditLogRepository extends Repository<AuditLog, Long> {

    AuditLog save(AuditLog entity);

    Optional<AuditLog> findTopByOrderBySequenceNoDesc();

    List<AuditLog> findAllByOrderBySequenceNoAsc();

    @EntityGraph(attributePaths = {"actorUser"})
    Page<AuditLog> findAllByOrderBySequenceNoDesc(Pageable pageable);

    @EntityGraph(attributePaths = {"actorUser"})
    Page<AuditLog> findByActionOrderBySequenceNoDesc(String action, Pageable pageable);
}
