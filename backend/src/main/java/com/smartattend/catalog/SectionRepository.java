package com.smartattend.catalog;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SectionRepository extends JpaRepository<Section, Long> {
    Page<Section> findByDepartmentId(Long departmentId, Pageable pageable);
    List<Section> findByDepartmentIdAndTermId(Long departmentId, Long termId);
    Optional<Section> findByDepartmentIdAndNameIgnoreCaseAndYearAndTermId(Long departmentId, String name, Integer year, Long termId);
    boolean existsByDepartmentIdAndNameIgnoreCaseAndYearAndTermId(Long departmentId, String name, Integer year, Long termId);
}
