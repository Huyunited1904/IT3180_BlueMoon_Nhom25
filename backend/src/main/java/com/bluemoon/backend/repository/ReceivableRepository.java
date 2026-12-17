package com.bluemoon.backend.repository;

import com.bluemoon.backend.entity.Receivable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReceivableRepository
        extends JpaRepository<Receivable, Long> {

    boolean existsByHousehold_IdAndFee_IdAndPeriod_Id(
        Long householdId,
        Long feeId,
        Long periodId
    );
}