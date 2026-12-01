package com.smartattend.session;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AttendanceSessionRepository extends JpaRepository<AttendanceSession, Long> {

    boolean existsBySlotIdAndSessionDate(Long slotId, LocalDate sessionDate);

    @EntityGraph(attributePaths = {"slot", "slot.room", "offering", "offering.subject", "offering.section", "faculty", "faculty.user"})
    Optional<AttendanceSession> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"slot", "slot.room", "offering", "offering.subject", "offering.section", "faculty", "faculty.user"})
    List<AttendanceSession> findByFacultyIdAndSessionDateOrderBySlotStartTimeAsc(Long facultyId, LocalDate sessionDate);

    @EntityGraph(attributePaths = {"slot", "slot.room", "offering", "offering.subject", "offering.section", "faculty", "faculty.user"})
    List<AttendanceSession> findByOfferingIdInAndSessionDateOrderBySlotStartTimeAsc(Collection<Long> offeringIds, LocalDate sessionDate);

    @EntityGraph(attributePaths = {"slot", "slot.room", "offering", "offering.subject"})
    List<AttendanceSession> findByStatusAndClosesAtBefore(SessionStatus status, Instant cutoff);

    @Query("""
            SELECT COUNT(s) FROM AttendanceSession s
            WHERE s.offering.id = :offeringId
              AND s.status = com.smartattend.session.SessionStatus.CLOSED
            """)
    long countClosedByOfferingId(@Param("offeringId") Long offeringId);

    List<AttendanceSession> findByOfferingIdAndStatusOrderBySessionDateDesc(Long offeringId, SessionStatus status);
}
