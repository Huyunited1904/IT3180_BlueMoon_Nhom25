package com.bluemoon.backend.service;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bluemoon.backend.dto.FinancialStatisticsResponse;
import com.bluemoon.backend.exception.ApiException;
import com.bluemoon.backend.repository.FinancialStatisticsRepository;

@Service
public class FinancialStatisticsService {

    private final FinancialStatisticsRepository statisticsRepository;

    public FinancialStatisticsService(
        FinancialStatisticsRepository statisticsRepository
    ) {
        this.statisticsRepository = statisticsRepository;
    }

    @Transactional(readOnly = true)
    public FinancialStatisticsResponse getStatistics(
        Long householdId,
        Long feeId,
        Long periodId
    ) {
        validateFilters(householdId, feeId, periodId);

        FinancialStatisticsRepository.StatisticsTotals totals =
            statisticsRepository.getTotals(
                householdId,
                feeId,
                periodId
            );

        return new FinancialStatisticsResponse(
            new FinancialStatisticsResponse.MandatoryStatistics(
                totals.amountDue(),
                totals.paidAmount(),
                totals.remainingAmount()
            ),
            new FinancialStatisticsResponse.VoluntaryStatistics(
                totals.voluntaryAmount()
            ),
            "VND"
        );
    }

    private void validateFilters(
        Long householdId,
        Long feeId,
        Long periodId
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();

        if (householdId != null && householdId <= 0) {
            fieldErrors.put(
                "householdId",
                "ID hộ gia đình phải là số nguyên dương."
            );
        }

        if (feeId != null && feeId <= 0) {
            fieldErrors.put(
                "feeId",
                "ID khoản thu phải là số nguyên dương."
            );
        }

        if (periodId != null && periodId <= 0) {
            fieldErrors.put(
                "periodId",
                "ID kỳ thu phải là số nguyên dương."
            );
        }

        if (!fieldErrors.isEmpty()) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_ERROR",
                "Tham số thống kê chưa hợp lệ.",
                fieldErrors
            );
        }
    }
}