package com.bluemoon.backend.controller;

import com.bluemoon.backend.dto.CreateFeePeriodRequest;
import com.bluemoon.backend.dto.FeePeriodResponse;
import com.bluemoon.backend.service.FeePeriodService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/fees/{feeId}/periods")
public class FeePeriodController {

    private final FeePeriodService feePeriodService;

    public FeePeriodController(FeePeriodService feePeriodService) {
        this.feePeriodService = feePeriodService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('FEE_CONFIG')")
    public ResponseEntity<FeePeriodResponse> createPeriod(
        @PathVariable("feeId") Long feeId,
        @Valid @RequestBody CreateFeePeriodRequest request
    ) {
        FeePeriodResponse response =
            feePeriodService.createPeriod(feeId, request);

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(response);
    }
}