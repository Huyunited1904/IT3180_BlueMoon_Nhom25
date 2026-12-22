package com.bluemoon.backend.repository;

import java.time.LocalDate;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.bluemoon.backend.dto.HouseholdResponse;
import com.bluemoon.backend.entity.Household;

public interface HouseholdRepository
        extends JpaRepository<Household, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT h FROM Household h WHERE h.id = :id")
    Optional<Household> findByIdForUpdate(@Param("id") Long id);

    boolean existsByCode(String code);

    boolean existsByApartment_IdAndStatus(
        Long apartmentId,
        String status
    );

    @Query("""
        SELECT h FROM Household h
        JOIN FETCH h.apartment
        WHERE h.id = :id
        """)
    Optional<Household> findWithApartmentById(
        @Param("id") Long id
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT h FROM Household h
        JOIN FETCH h.apartment
        WHERE h.id = :id
        """)
    Optional<Household> findWithApartmentByIdForUpdate(
        @Param("id") Long id
    );

    @Query(
        value = """
            SELECT new com.bluemoon.backend.dto.HouseholdResponse(
                h.id,
                h.code,
                a.code,
                headResident.fullName,
                h.contactPhone,
                a.area,
                h.status
            )
            FROM Household h
            JOIN h.apartment a
            LEFT JOIN ResidenceHistory headRh
                ON headRh.householdId = h.id
                AND headRh.relationshipToHead = com.bluemoon.backend.entity.RelationshipToHead.CHU_HO
                AND headRh.moveInDate <= :today
                AND (headRh.moveOutDate IS NULL OR :today < headRh.moveOutDate)
            LEFT JOIN Resident headResident
                ON headResident.id = headRh.residentId
            WHERE (:apartmentCode IS NULL OR a.code = :apartmentCode)
              AND (:status IS NULL OR h.status = :status)
              AND (
                  :keyword IS NULL
                  OR LOWER(h.code) LIKE LOWER(CONCAT('%', :keyword, '%'))
                  OR (
                      headResident.fullName IS NOT NULL
                      AND LOWER(headResident.fullName)
                          LIKE LOWER(CONCAT('%', :keyword, '%'))
                  )
              )
            ORDER BY h.code ASC, h.id ASC
            """,
        countQuery = """
            SELECT COUNT(h.id)
            FROM Household h
            JOIN h.apartment a
            LEFT JOIN ResidenceHistory headRh
                ON headRh.householdId = h.id
                AND headRh.relationshipToHead = com.bluemoon.backend.entity.RelationshipToHead.CHU_HO
                AND headRh.moveInDate <= :today
                AND (headRh.moveOutDate IS NULL OR :today < headRh.moveOutDate)
            LEFT JOIN Resident headResident
                ON headResident.id = headRh.residentId
            WHERE (:apartmentCode IS NULL OR a.code = :apartmentCode)
              AND (:status IS NULL OR h.status = :status)
              AND (
                  :keyword IS NULL
                  OR LOWER(h.code) LIKE LOWER(CONCAT('%', :keyword, '%'))
                  OR (
                      headResident.fullName IS NOT NULL
                      AND LOWER(headResident.fullName)
                          LIKE LOWER(CONCAT('%', :keyword, '%'))
                  )
              )
            """
    )
    Page<HouseholdResponse> searchHouseholds(
        @Param("keyword") String keyword,
        @Param("apartmentCode") String apartmentCode,
        @Param("status") String status,
        @Param("today") LocalDate today,
        Pageable pageable
    );
}