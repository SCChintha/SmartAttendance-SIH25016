package com.smartattend.attendance;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, Long> {

    boolean existsBySessionIdAndStudentId(Long sessionId, Long studentId);

    boolean existsBySessionIdAndDeviceHashAndStudentIdNot(Long sessionId, String deviceHash, Long studentId);

    Optional<AttendanceRecord> findBySessionIdAndStudentId(Long sessionId, Long studentId);

    @EntityGraph(attributePaths = {"student", "student.user", "markedBy"})
    List<AttendanceRecord> findBySessionIdOrderByStudentRollNumberAsc(Long sessionId);

    @EntityGraph(attributePaths = {"session", "session.slot", "session.slot.room", "session.offering", "session.offering.subject"})
    List<AttendanceRecord> findByStudentIdAndSessionOfferingIdOrderBySessionSessionDateDesc(Long studentId, Long offeringId);

    @Query("""
            SELECT ar.student.id FROM AttendanceRecord ar
            WHERE ar.session.id = :sessionId
            """)
    List<Long> findStudentIdsWithRecordInSession(@Param("sessionId") Long sessionId);

    long countBySessionIdAndStatusIn(Long sessionId, List<AttendanceStatus> statuses);
}
