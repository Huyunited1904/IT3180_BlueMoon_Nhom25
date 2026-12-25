package com.bluemoon.backend.controller;

import com.bluemoon.backend.dto.CreateReceivableRequest;
import com.bluemoon.backend.dto.ReceivableResponse;
import com.bluemoon.backend.service.ReceivableService;
import com.bluemoon.backend.config.BlueMoonUserPrincipal;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Thêm import BlueMoonUserPrincipal theo package thực tế của dự án.

@RestController
@RequestMapping("/api/receivables")
public class ReceivableController {

    private final ReceivableService receivableService;

    public ReceivableController(
        ReceivableService receivableService
    ) {
        this.receivableService = receivableService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('FEE_CONFIG')")
    public ResponseEntity<ReceivableResponse> createReceivable(
        @Valid @RequestBody CreateReceivableRequest request,
        @AuthenticationPrincipal BlueMoonUserPrincipal principal
    ) {
        ReceivableResponse response =
            receivableService.createReceivable(
                request,
                principal.getUserId()
            );

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(response);
    }
}