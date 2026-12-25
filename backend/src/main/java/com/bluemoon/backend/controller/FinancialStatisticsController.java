package com.bluemoon.backend.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bluemoon.backend.dto.FinancialStatisticsResponse;
import com.bluemoon.backend.exception.ApiException;
import com.bluemoon.backend.service.FinancialStatisticsService;

@RestController
@RequestMapping("/api/financial-statistics")
public class FinancialStatisticsController {

    private final FinancialStatisticsService statisticsService;

    public FinancialStatisticsController(
        FinancialStatisticsService statisticsService
    ) {
        this.statisticsService = statisticsService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('REPORT_VIEW')")
    public FinancialStatisticsResponse getStatistics(
        @RequestParam(name = "householdId", required = false)
        String householdId,

        @RequestParam(name = "feeId", required = false)
        String feeId,

        @RequestParam(name = "periodId", required = false)
        String periodId
    ) {
        // Parse explicitly: malformed and empty values must be 400, not 500 or
        // silently treated as absent filters by Spring's numeric conversion.
        Map<String, String> errors = new LinkedHashMap<>();
        Long household = parseId("householdId", householdId, errors);
        Long fee = parseId("feeId", feeId, errors);
        Long period = parseId("periodId", periodId, errors);
        if (!errors.isEmpty()) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_ERROR",
                "Tham số thống kê chưa hợp lệ.",
                errors
            );
        }
        return statisticsService.getStatistics(household, fee, period);
    }

    private Long parseId(String name, String value, Map<String, String> errors) {
        if (value == null) {
            return null;
        }
        try {
            if (value.matches("[0-9]+")) {
                long id = Long.parseLong(value);
                if (id > 0) {
                    return id;
                }
            }
        } catch (NumberFormatException ignored) {
            // Too large for a Long.
        }
        errors.put(name, "ID phải là số nguyên dương.");
        return null;
    }
}
