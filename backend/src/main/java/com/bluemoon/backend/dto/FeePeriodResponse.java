package com.bluemoon.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record FeePeriodResponse(
    Long id,
    Long feeId,
    String code,
    String name,
    LocalDate startDate,
    LocalDate endDate,
    LocalDate dueDate,
    BigDecimal unitPrice,
    String unit,
    String status
) {}