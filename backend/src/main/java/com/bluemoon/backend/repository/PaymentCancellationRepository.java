package com.bluemoon.backend.repository;

import com.bluemoon.backend.entity.PaymentCancellation;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentCancellationRepository
        extends JpaRepository<PaymentCancellation, Long> {

    boolean existsByTransaction_Id(Long transactionId);
}