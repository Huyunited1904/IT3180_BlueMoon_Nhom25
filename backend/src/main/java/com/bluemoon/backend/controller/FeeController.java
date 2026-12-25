package com.bluemoon.backend.controller;

import com.bluemoon.backend.dto.CreateFeeRequest;
import com.bluemoon.backend.dto.FeeResponse;
import com.bluemoon.backend.service.FeeService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/fees")
public class FeeController {

    private final FeeService feeService;

    public FeeController(FeeService feeService) {
        this.feeService = feeService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('FEE_CONFIG')")
    public ResponseEntity<FeeResponse> createFee(
        @Valid @RequestBody CreateFeeRequest request
    ) {
        FeeResponse response = feeService.createFee(request);

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(response);
    }
}