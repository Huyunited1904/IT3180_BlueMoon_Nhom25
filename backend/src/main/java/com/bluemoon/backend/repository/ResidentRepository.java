package com.bluemoon.backend.repository;

import com.bluemoon.backend.dto.ResidentResponse;
import com.bluemoon.backend.entity.Resident;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ResidentRepository extends JpaRepository<Resident, Long> {

    boolean existsByResidentCode(String residentCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Resident r WHERE r.id = :id")
    Optional<Resident> findByIdForUpdate(@Param("id") Long id);

    @Query(
        value = """
            SELECT new com.bluemoon.backend.dto.ResidentResponse(
                r.id,
                r.residentCode,
                r.fullName,
                hh.id,
                hh.householdCode,
                rh.relationshipToHead
            )
            FROM Resident r
            LEFT JOIN ResidenceHistory rh
                ON rh.resident = r
                AND rh.moveInDate <= :today
                AND (rh.moveOutDate IS NULL OR :today < rh.moveOutDate)
            LEFT JOIN rh.household hh
            WHERE (:householdId IS NULL OR hh.id = :householdId)
              AND (
                  :keyword IS NULL
                  OR LOWER(r.residentCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                  OR LOWER(r.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
              )
            ORDER BY r.residentCode ASC, r.id ASC
            """,
        countQuery = """
            SELECT COUNT(r.id)
            FROM Resident r
            LEFT JOIN ResidenceHistory rh
                ON rh.resident = r
                AND rh.moveInDate <= :today
                AND (rh.moveOutDate IS NULL OR :today < rh.moveOutDate)
            LEFT JOIN rh.household hh
            WHERE (:householdId IS NULL OR hh.id = :householdId)
              AND (
                  :keyword IS NULL
                  OR LOWER(r.residentCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                  OR LOWER(r.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
              )
            """
    )
    Page<ResidentResponse> searchResidents(
        @Param("keyword") String keyword,
        @Param("householdId") Long householdId,
        @Param("today") LocalDate today,
        Pageable pageable
    );
}