package com.bluemoon.backend.repository;

import com.bluemoon.backend.entity.Fee;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeeRepository extends JpaRepository<Fee, Long> {

    boolean existsByCode(String code);
}