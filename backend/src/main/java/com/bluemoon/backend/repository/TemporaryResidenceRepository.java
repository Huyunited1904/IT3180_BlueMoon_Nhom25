package com.bluemoon.backend.repository;

import com.bluemoon.backend.entity.TemporaryRecordType;
import com.bluemoon.backend.entity.TemporaryResidence;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TemporaryResidenceRepository extends JpaRepository<TemporaryResidence, Long> {

    @Query("""
        SELECT COUNT(t) > 0
        FROM TemporaryResidence t
        WHERE t.residentId = :residentId
          AND t.householdId = :householdId
          AND t.recordType = :recordType
          AND (t.endDate IS NULL OR t.endDate >= :effectiveDate)
        """)
    boolean existsConflictingTemporaryAbsence(
        @Param("residentId") Long residentId,
        @Param("householdId") Long householdId,
        @Param("recordType") TemporaryRecordType recordType,
        @Param("effectiveDate") LocalDate effectiveDate
    );
}
