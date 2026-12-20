package com.bluemoon.backend.repository;

import com.bluemoon.backend.dto.HouseholdDetailResponse;
import com.bluemoon.backend.entity.RelationshipToHead;
import com.bluemoon.backend.entity.ResidenceHistory;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ResidenceHistoryRepository extends JpaRepository<ResidenceHistory, Long> {

    // === Các phương thức biến động cư trú dùng chung với Nhật Huy (US-06, US-07) ===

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

    // === Các phương thức quản lý hồ sơ & tra cứu của Hưng (US-04, US-05, US-15) ===

    @Query("""
        SELECT res, rh.relationshipToHead
        FROM ResidenceHistory rh
        JOIN Resident res ON res.id = rh.residentId
        WHERE rh.householdId = :householdId
          AND rh.moveInDate <= :today
          AND (rh.moveOutDate IS NULL OR :today < rh.moveOutDate)
        ORDER BY
          CASE WHEN rh.relationshipToHead = com.bluemoon.backend.entity.RelationshipToHead.CHU_HO THEN 0 ELSE 1 END,
          res.residentCode ASC,
          res.id ASC
        """)
    List<Object[]> findCurrentMembersWithRoleByHouseholdId(
        @Param("householdId") Long householdId,
        @Param("today") LocalDate today
    );

    @Query("""
        SELECT rh FROM ResidenceHistory rh
        WHERE rh.residentId = :residentId
          AND rh.moveInDate <= :today
          AND (rh.moveOutDate IS NULL OR :today < rh.moveOutDate)
        """)
    Optional<ResidenceHistory> findCurrentByResidentId(
        @Param("residentId") Long residentId,
        @Param("today") LocalDate today
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT rh FROM ResidenceHistory rh
        WHERE rh.residentId = :residentId
          AND rh.moveOutDate IS NULL
        """)
    Optional<ResidenceHistory> findOpenByResidentIdForUpdate(@Param("residentId") Long residentId);
}