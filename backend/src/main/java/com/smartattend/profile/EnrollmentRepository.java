package com.smartattend.profile;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {
    @EntityGraph(attributePaths = {"offering", "offering.subject", "offering.section", "offering.term", "student", "student.user"})
    List<Enrollment> findByStudentIdAndStatus(Long studentId, EnrollmentStatus status);

    @EntityGraph(attributePaths = {"student", "student.user"})
    List<Enrollment> findByOfferingIdAndStatus(Long offeringId, EnrollmentStatus status);

    Optional<Enrollment> findByStudentIdAndOfferingId(Long studentId, Long offeringId);
    boolean existsByStudentIdAndOfferingIdAndStatus(Long studentId, Long offeringId, EnrollmentStatus status);
    long countByOfferingIdAndStatus(Long offeringId, EnrollmentStatus status);
}
