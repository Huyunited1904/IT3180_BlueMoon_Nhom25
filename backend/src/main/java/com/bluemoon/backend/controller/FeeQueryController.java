package com.bluemoon.backend.controller;

import com.bluemoon.backend.dto.FeePage;
import com.bluemoon.backend.dto.FeePeriodResponse;
import com.bluemoon.backend.dto.FeeResponse;
import com.bluemoon.backend.service.FeeQueryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/fees")
@PreAuthorize("hasAnyAuthority('FEE_CONFIG', 'PAYMENT_RECORD', 'REPORT_VIEW')")
public class FeeQueryController {
    private final FeeQueryService service;

    public FeeQueryController(FeeQueryService service) {
        this.service = service;
    }

    @GetMapping
    public FeePage<FeeResponse> fees(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String type,
        @RequestParam(required = false) String active,
        @RequestParam(required = false) String page,
        @RequestParam(required = false) String size
    ) {
        return service.fees(keyword, type, active, page, size);
    }

    @GetMapping("/{feeId}/periods")
    public FeePage<FeePeriodResponse> periods(
        @PathVariable String feeId,
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String page,
        @RequestParam(required = false) String size
    ) {
        return service.periods(feeId, keyword, status, page, size);
    }
}
