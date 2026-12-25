package com.bluemoon.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ReceivableResponse(

    Long id,

    Long householdId,
    String householdCode,
    String apartmentCode,

    Long feeId,
    String feeName,

    Long periodId,
    String periodName,

    String calculationMethod,

    BigDecimal areaApplied,
    BigDecimal unitPriceApplied,

    BigDecimal amountDue,
    BigDecimal paidAmount,
    BigDecimal remainingAmount,

    LocalDate dueDate,
    String paymentStatus,
    boolean isOverdue,

    String currency,
    String note

) {
}