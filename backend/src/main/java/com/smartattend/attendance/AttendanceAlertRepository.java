package com.smartattend.attendance;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AttendanceAlertRepository extends JpaRepository<AttendanceAlert, Long> {
    @EntityGraph(attributePaths = {"offering", "offering.subject", "offering.section"})
    List<AttendanceAlert> findByStudentIdAndAcknowledgedFalseOrderByCreatedAtDesc(Long studentId);

    Optional<AttendanceAlert> findByStudentIdAndOfferingIdAndTypeAndAcknowledged(
            Long studentId, Long offeringId, AlertType type, boolean acknowledged);
}
