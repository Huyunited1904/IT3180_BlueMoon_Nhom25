package com.bluemoon.backend.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bluemoon.backend.dto.FinancialStatisticsResponse;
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
        Long householdId,

        @RequestParam(name = "feeId", required = false)
        Long feeId,

        @RequestParam(name = "periodId", required = false)
        Long periodId
    ) {
        return statisticsService.getStatistics(
            householdId,
            feeId,
            periodId
        );
    }
}