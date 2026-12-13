package com.bluemoon.backend.repository;

import com.bluemoon.backend.entity.Fee;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FeeRepository extends JpaRepository<Fee, Long> {

    boolean existsByCode(String code);

    @Query("""
        select f from Fee f
        where (:type is null or f.type = :type)
          and (:active is null or f.active = :active)
          and (:keyword = '' or locate(lower(:keyword), lower(f.code)) > 0
               or locate(lower(:keyword), lower(f.name)) > 0)
        order by f.code asc, f.id asc
        """)
    Page<Fee> search(String keyword, String type, Boolean active, Pageable pageable);
}
