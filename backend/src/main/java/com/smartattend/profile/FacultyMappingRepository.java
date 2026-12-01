package com.smartattend.profile;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FacultyMappingRepository extends JpaRepository<FacultyMapping, Long> {
    @EntityGraph(attributePaths = {"faculty", "faculty.user", "offering", "offering.subject", "offering.section", "offering.term"})
    List<FacultyMapping> findByFacultyId(Long facultyId);

    @EntityGraph(attributePaths = {"faculty", "faculty.user", "offering", "offering.subject", "offering.section", "offering.term"})
    Page<FacultyMapping> findByStatus(FacultyMappingStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"faculty", "faculty.user", "offering", "offering.subject", "offering.section", "offering.term"})
    Page<FacultyMapping> findAll(Pageable pageable);

    Optional<FacultyMapping> findByFacultyIdAndOfferingId(Long facultyId, Long offeringId);
    boolean existsByFacultyIdAndOfferingIdAndStatus(Long facultyId, Long offeringId, FacultyMappingStatus status);
}
