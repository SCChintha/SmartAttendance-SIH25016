package com.smartattend.catalog;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CourseOfferingRepository extends JpaRepository<CourseOffering, Long> {
    @EntityGraph(attributePaths = {"subject", "section", "section.department", "term"})
    Page<CourseOffering> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"subject", "section", "section.department", "term"})
    List<CourseOffering> findBySectionId(Long sectionId);

    @EntityGraph(attributePaths = {"subject", "section", "section.department", "term"})
    Optional<CourseOffering> findBySubjectIdAndSectionIdAndTermId(Long subjectId, Long sectionId, Long termId);

    boolean existsBySubjectIdAndSectionIdAndTermId(Long subjectId, Long sectionId, Long termId);
}
