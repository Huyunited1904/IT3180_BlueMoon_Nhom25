package com.bluemoon.backend.repository;

import com.bluemoon.backend.entity.RelationshipToHead;
import com.bluemoon.backend.entity.ResidenceHistory;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ResidenceHistoryRepository extends JpaRepository<ResidenceHistory, Long> {

    Optional<ResidenceHistory> findByResidentIdAndMoveOutDateIsNull(Long residentId);

    boolean existsByResidentIdAndMoveInDate(Long residentId, LocalDate moveInDate);

    @Query("""
        SELECT MAX(CASE WHEN r.moveOutDate IS NOT NULL THEN r.moveOutDate ELSE r.moveInDate END)
        FROM ResidenceHistory r
        WHERE r.residentId = :residentId
        """)
    Optional<LocalDate> findLatestEventDateByResidentId(@Param("residentId") Long residentId);

    @Query("""
        SELECT COUNT(r) > 0
        FROM ResidenceHistory r
        WHERE r.residentId = :residentId
          AND (r.moveOutDate IS NULL OR :effectiveDate < r.moveOutDate)
        """)
    boolean existsOverlappingOpenPeriodForResident(
        @Param("residentId") Long residentId,
        @Param("effectiveDate") LocalDate effectiveDate
    );

    @Query("""
        SELECT COUNT(r) > 0
        FROM ResidenceHistory r
        WHERE r.householdId = :householdId
          AND r.relationshipToHead = :headRole
          AND (r.moveOutDate IS NULL OR :effectiveDate < r.moveOutDate)
        """)
    boolean existsOverlappingOpenHeadForHousehold(
        @Param("householdId") Long householdId,
        @Param("headRole") RelationshipToHead headRole,
        @Param("effectiveDate") LocalDate effectiveDate
    );

    @Query("""
        SELECT COUNT(r) > 0
        FROM ResidenceHistory r
        WHERE r.residentId = :residentId
          AND r.id <> :excludeId
          AND (r.moveOutDate IS NULL OR :moveInDate < r.moveOutDate)
          AND r.moveInDate < :moveOutDate
        """)
    boolean existsOverlappingClosedPeriodForResident(
        @Param("residentId") Long residentId,
        @Param("excludeId") Long excludeId,
        @Param("moveInDate") LocalDate moveInDate,
        @Param("moveOutDate") LocalDate moveOutDate
    );

    @Query("""
        SELECT COUNT(r) > 0
        FROM ResidenceHistory r
        WHERE r.residentId = :residentId
          AND r.householdId = :householdId
          AND r.moveInDate <= :startDate
          AND r.moveOutDate IS NULL
        """)
    boolean existsOpenResidencePeriodForAbsence(
        @Param("residentId") Long residentId,
        @Param("householdId") Long householdId,
        @Param("startDate") LocalDate startDate
    );

    @Query("""
        SELECT COUNT(r) > 0
        FROM ResidenceHistory r
        WHERE r.residentId = :residentId
          AND r.householdId = :householdId
          AND r.moveInDate <= :startDate
          AND (r.moveOutDate IS NULL OR :endDate < r.moveOutDate)
        """)
    boolean existsCoveringResidencePeriodForClosedAbsence(
        @Param("residentId") Long residentId,
        @Param("householdId") Long householdId,
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate
    );
}
