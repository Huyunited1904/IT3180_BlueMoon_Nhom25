package com.bluemoon.backend.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record PaymentTransactionResponse(

    Long id,
    String transactionCode,

    Long receivableId,

    Long householdId,
    String householdCode,
    String apartmentCode,

    Long feeId,
    String feeName,
    String feeType,

    Long periodId,
    String periodName,

    BigDecimal amount,
    String currency,

    String paymentMethod,
    String referenceCode,
    String note,

    OffsetDateTime collectedAt,
    ActorResponse collectedBy,

    String status,
    CancellationResponse cancellation

) {

    public record ActorResponse(
        Long id,
        String username,
        String fullName
    ) {
    }

    public record CancellationResponse(
        OffsetDateTime cancelledAt,
        ActorResponse cancelledBy,
        String reason
    ) {
    }
}