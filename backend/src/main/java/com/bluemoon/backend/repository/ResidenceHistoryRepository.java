package com.bluemoon.backend.repository;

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

    @Query("""
        SELECT rh FROM ResidenceHistory rh
        JOIN FETCH rh.resident r
        WHERE rh.household.id = :householdId
          AND rh.moveInDate <= :today
          AND (rh.moveOutDate IS NULL OR :today < rh.moveOutDate)
        ORDER BY
          CASE WHEN rh.relationshipToHead = com.bluemoon.backend.entity.RelationshipToHead.CHU_HO THEN 0 ELSE 1 END,
          r.residentCode ASC,
          r.id ASC
        """)
    List<ResidenceHistory> findCurrentMembersByHouseholdId(
        @Param("householdId") Long householdId,
        @Param("today") LocalDate today
    );

    @Query("""
        SELECT rh FROM ResidenceHistory rh
        JOIN FETCH rh.household hh
        JOIN FETCH hh.apartment
        WHERE rh.resident.id = :residentId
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
        JOIN FETCH rh.household hh
        WHERE rh.resident.id = :residentId
          AND rh.moveOutDate IS NULL
        """)
    Optional<ResidenceHistory> findOpenByResidentIdForUpdate(@Param("residentId") Long residentId);

    @Query("""
        SELECT COUNT(rh.id) > 0 FROM ResidenceHistory rh
        WHERE rh.household.id = :householdId
          AND rh.relationshipToHead = com.bluemoon.backend.entity.RelationshipToHead.CHU_HO
          AND (rh.moveOutDate IS NULL OR :moveInDate < rh.moveOutDate)
        """)
    boolean existsOverlappingHeadOfHousehold(
        @Param("householdId") Long householdId,
        @Param("moveInDate") LocalDate moveInDate
    );
}