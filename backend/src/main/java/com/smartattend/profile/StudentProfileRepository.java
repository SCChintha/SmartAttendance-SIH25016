package com.smartattend.profile;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudentProfileRepository extends JpaRepository<StudentProfile, Long> {
    @EntityGraph(attributePaths = {"user", "department", "section", "section.term"})
    Optional<StudentProfile> findByUserId(Long userId);

    Optional<StudentProfile> findByRollNumberIgnoreCase(String rollNumber);
    boolean existsByRollNumberIgnoreCase(String rollNumber);
    List<StudentProfile> findBySectionId(Long sectionId);
}
