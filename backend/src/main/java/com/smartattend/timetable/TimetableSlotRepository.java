package com.smartattend.timetable;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface TimetableSlotRepository extends JpaRepository<TimetableSlot, Long> {

    @EntityGraph(attributePaths = {"offering", "offering.subject", "offering.section", "offering.section.department", "faculty", "faculty.user", "room"})
    Page<TimetableSlot> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"offering", "offering.subject", "offering.section", "faculty", "faculty.user", "room"})
    @Query("""
            SELECT ts FROM TimetableSlot ts
            WHERE ts.active = true
              AND ts.dayOfWeek = :dayOfWeek
              AND ts.validFrom <= :date
              AND ts.validTo >= :date
            """)
    List<TimetableSlot> findActiveForDate(@Param("dayOfWeek") Integer dayOfWeek, @Param("date") LocalDate date);

    @Query("""
            SELECT ts FROM TimetableSlot ts
            WHERE ts.active = true
              AND (:excludeId IS NULL OR ts.id <> :excludeId)
              AND ts.dayOfWeek = :dayOfWeek
              AND ts.validFrom <= :validTo
              AND ts.validTo >= :validFrom
              AND ts.startTime < :endTime
              AND ts.endTime > :startTime
              AND (ts.room.id = :roomId
                   OR ts.faculty.id = :facultyId
                   OR ts.offering.section.id = :sectionId)
            """)
    List<TimetableSlot> findOverlappingSlots(@Param("excludeId") Long excludeId,
                                             @Param("dayOfWeek") Integer dayOfWeek,
                                             @Param("startTime") LocalTime startTime,
                                             @Param("endTime") LocalTime endTime,
                                             @Param("validFrom") LocalDate validFrom,
                                             @Param("validTo") LocalDate validTo,
                                             @Param("roomId") Long roomId,
                                             @Param("facultyId") Long facultyId,
                                             @Param("sectionId") Long sectionId);
}
