package com.bluemoon.backend.controller;

import com.bluemoon.backend.config.BlueMoonUserPrincipal;
import com.bluemoon.backend.dto.CreatePaymentRequest;
import com.bluemoon.backend.dto.PaymentTransactionResponse;
import com.bluemoon.backend.service.PaymentService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/transactions")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PAYMENT_RECORD')")
    public ResponseEntity<PaymentTransactionResponse> recordPayment(
        @Valid @RequestBody CreatePaymentRequest request,
        @AuthenticationPrincipal BlueMoonUserPrincipal principal
    ) {
        PaymentService.PaymentResult result =
            paymentService.recordPayment(
                request,
                principal.getUserId()
            );

        HttpStatus status = result.created()
            ? HttpStatus.CREATED
            : HttpStatus.OK;

        return ResponseEntity
            .status(status)
            .body(result.response());
    }
}