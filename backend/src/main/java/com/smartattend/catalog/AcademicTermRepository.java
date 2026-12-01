package com.smartattend.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AcademicTermRepository extends JpaRepository<AcademicTerm, Long> {
    Optional<AcademicTerm> findByCurrentTrue();
    Optional<AcademicTerm> findByNameIgnoreCase(String name);
    boolean existsByNameIgnoreCase(String name);

    @Modifying
    @Query("UPDATE AcademicTerm t SET t.current = false WHERE t.id <> :keepId AND t.current = true")
    int clearOtherCurrentTerms(@Param("keepId") Long keepId);
}
