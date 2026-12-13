package com.bluemoon.backend.repository;

import com.bluemoon.backend.entity.FeePeriod;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeePeriodRepository
        extends JpaRepository<FeePeriod, Long> {

    boolean existsByFee_IdAndCode(Long feeId, String code);
}