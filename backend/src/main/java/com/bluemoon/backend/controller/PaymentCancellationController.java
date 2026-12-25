package com.bluemoon.backend.controller;

import com.bluemoon.backend.config.BlueMoonUserPrincipal;
import com.bluemoon.backend.dto.CancelPaymentRequest;
import com.bluemoon.backend.dto.PaymentCancellationResponse;
import com.bluemoon.backend.service.PaymentCancellationService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/transactions")
public class PaymentCancellationController {

    private final PaymentCancellationService cancellationService;

    public PaymentCancellationController(
        PaymentCancellationService cancellationService
    ) {
        this.cancellationService = cancellationService;
    }

    @PostMapping("/{transactionId}/cancellations")
    @PreAuthorize("hasAuthority('PAYMENT_CANCEL')")
    public ResponseEntity<PaymentCancellationResponse> cancelPayment(
        @PathVariable("transactionId") Long transactionId,
        @Valid @RequestBody CancelPaymentRequest request,
        @AuthenticationPrincipal BlueMoonUserPrincipal principal
    ) {
        PaymentCancellationResponse response =
            cancellationService.cancelPayment(
                transactionId,
                request,
                principal.getUserId()
            );

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(response);
    }
}