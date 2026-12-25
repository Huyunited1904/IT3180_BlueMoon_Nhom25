package com.bluemoon.backend.dto;

import com.bluemoon.backend.dto.PaymentTransactionResponse.CancellationResponse;

public record PaymentCancellationResponse(

    Long transactionId,
    String transactionCode,
    String status,
    CancellationResponse cancellation

) {
}