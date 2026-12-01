package com.smartattend.profile;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FacultyProfileRepository extends JpaRepository<FacultyProfile, Long> {
    @EntityGraph(attributePaths = {"user", "department"})
    Optional<FacultyProfile> findByUserId(Long userId);

    Optional<FacultyProfile> findByEmployeeIdIgnoreCase(String employeeId);
    boolean existsByEmployeeIdIgnoreCase(String employeeId);
}
