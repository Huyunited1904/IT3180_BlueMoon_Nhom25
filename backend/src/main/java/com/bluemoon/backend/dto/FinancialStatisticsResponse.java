package com.bluemoon.backend.dto;

import java.math.BigDecimal;

public record FinancialStatisticsResponse(
    MandatoryStatistics mandatory,
    VoluntaryStatistics voluntary,
    String currency
) {

    public record MandatoryStatistics(
        BigDecimal amountDue,
        BigDecimal paidAmount,
        BigDecimal remainingAmount
    ) {
    }

    public record VoluntaryStatistics(
        BigDecimal totalAmount
    ) {
    }
}