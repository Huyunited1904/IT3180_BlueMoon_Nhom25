package com.bluemoon.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelPaymentRequest(

    @NotBlank(message = "Vui lòng nhập lý do hủy giao dịch.")
    @Size(
        max = 500,
        message = "Lý do hủy không được vượt quá 500 ký tự."
    )
    String reason

) {

    public CancelPaymentRequest {
        if (reason != null) {
            reason = reason.strip();
        }
    }
}