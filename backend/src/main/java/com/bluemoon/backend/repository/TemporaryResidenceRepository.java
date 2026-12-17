package com.bluemoon.backend.repository;

import com.bluemoon.backend.dto.TemporaryResidenceView;
import com.bluemoon.backend.entity.TemporaryRecordType;
import com.bluemoon.backend.entity.TemporaryResidence;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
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

    @Query("""
        SELECT COUNT(t) > 0
        FROM TemporaryResidence t
        WHERE t.residentId = :residentId
          AND t.householdId = :householdId
          AND t.recordType = :recordType
          AND t.id <> :excludeId
          AND (t.endDate IS NULL OR t.endDate >= :startDate)
        """)
    boolean existsOverlappingOpenRegistration(
        @Param("residentId") Long residentId,
        @Param("householdId") Long householdId,
        @Param("recordType") TemporaryRecordType recordType,
        @Param("startDate") LocalDate startDate,
        @Param("excludeId") Long excludeId
    );

    @Query("""
        SELECT COUNT(t) > 0
        FROM TemporaryResidence t
        WHERE t.residentId = :residentId
          AND t.householdId = :householdId
          AND t.recordType = :recordType
          AND t.id <> :excludeId
          AND t.startDate <= :endDate
          AND (t.endDate IS NULL OR t.endDate >= :startDate)
        """)
    boolean existsOverlappingClosedRegistration(
        @Param("residentId") Long residentId,
        @Param("householdId") Long householdId,
        @Param("recordType") TemporaryRecordType recordType,
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate,
        @Param("excludeId") Long excludeId
    );

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
        UPDATE TemporaryResidence t
        SET t.endDate = :endDate,
            t.locationAddress = :locationAddress,
            t.reason = :reason,
            t.version = t.version + 1
        WHERE t.id = :id
          AND t.version = :expectedVersion
        """)
    int updateEditableFieldsAtomic(
        @Param("id") Long id,
        @Param("expectedVersion") Long expectedVersion,
        @Param("endDate") LocalDate endDate,
        @Param("locationAddress") String locationAddress,
        @Param("reason") String reason
    );

    @Query("""
        SELECT new com.bluemoon.backend.dto.TemporaryResidenceView(
            t.id,
            t.residentId,
            r.residentCode,
            r.fullName,
            t.householdId,
            h.householdCode,
            a.apartmentCode,
            t.recordType,
            t.startDate,
            t.endDate,
            t.locationAddress,
            t.reason,
            t.version
        )
        FROM TemporaryResidence t
        JOIN Resident r ON r.id = t.residentId
        JOIN Household h ON h.id = t.householdId
        JOIN Apartment a ON a.id = h.apartmentId
        WHERE t.id = :id
        """)
    Optional<TemporaryResidenceView> findDetailViewById(@Param("id") Long id);

    @Query(
        value = """
            SELECT new com.bluemoon.backend.dto.TemporaryResidenceView(
                t.id,
                t.residentId,
                r.residentCode,
                r.fullName,
                t.householdId,
                h.householdCode,
                a.apartmentCode,
                t.recordType,
                t.startDate,
                t.endDate,
                t.locationAddress,
                t.reason,
                t.version
            )
            FROM TemporaryResidence t
            JOIN Resident r ON r.id = t.residentId
            JOIN Household h ON h.id = t.householdId
            JOIN Apartment a ON a.id = h.apartmentId
            WHERE (:residentId IS NULL OR t.residentId = :residentId)
              AND (:householdId IS NULL OR t.householdId = :householdId)
              AND (:recordType IS NULL OR t.recordType = :recordType)
              AND (:toDate IS NULL OR t.startDate <= :toDate)
              AND (:fromDate IS NULL OR t.endDate IS NULL OR t.endDate >= :fromDate)
            ORDER BY t.startDate DESC, t.id DESC
            """,
        countQuery = """
            SELECT COUNT(t)
            FROM TemporaryResidence t
            WHERE (:residentId IS NULL OR t.residentId = :residentId)
              AND (:householdId IS NULL OR t.householdId = :householdId)
              AND (:recordType IS NULL OR t.recordType = :recordType)
              AND (:toDate IS NULL OR t.startDate <= :toDate)
              AND (:fromDate IS NULL OR t.endDate IS NULL OR t.endDate >= :fromDate)
            """
    )
    Page<TemporaryResidenceView> search(
        @Param("residentId") Long residentId,
        @Param("householdId") Long householdId,
        @Param("recordType") TemporaryRecordType recordType,
        @Param("fromDate") LocalDate fromDate,
        @Param("toDate") LocalDate toDate,
        Pageable pageable
    );
}
