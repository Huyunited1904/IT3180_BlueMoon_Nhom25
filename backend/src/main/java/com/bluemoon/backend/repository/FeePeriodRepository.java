package com.bluemoon.backend.repository;

import com.bluemoon.backend.entity.FeePeriod;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FeePeriodRepository
        extends JpaRepository<FeePeriod, Long> {

    boolean existsByFee_IdAndCode(Long feeId, String code);

    @Query("""
        select p from FeePeriod p
        where p.fee.id = :feeId
          and (:status is null or p.status = :status)
          and (:keyword = '' or locate(lower(:keyword), lower(p.code)) > 0
               or locate(lower(:keyword), lower(p.name)) > 0)
        order by p.startDate desc, p.id desc
        """)
    Page<FeePeriod> search(Long feeId, String keyword, String status, Pageable pageable);
}
