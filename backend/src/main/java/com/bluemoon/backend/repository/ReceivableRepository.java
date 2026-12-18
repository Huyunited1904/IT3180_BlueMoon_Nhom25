package com.bluemoon.backend.repository;
import java.util.Optional;
import com.bluemoon.backend.entity.Receivable;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReceivableRepository
        extends JpaRepository<Receivable, Long> {

    boolean existsByHousehold_IdAndFee_IdAndPeriod_Id(
        Long householdId,
        Long feeId,
        Long periodId
    );
     @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Receivable r WHERE r.id = :id")
    Optional<Receivable> findByIdForUpdate(@Param("id") Long id);
}