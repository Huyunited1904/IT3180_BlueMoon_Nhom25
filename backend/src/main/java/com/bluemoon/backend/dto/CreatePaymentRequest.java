package com.bluemoon.backend.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreatePaymentRequest(

    @NotNull(message = "Vui lòng chọn khoản phải thu.")
    @Positive(message = "ID khoản phải thu phải lớn hơn 0.")
    Long receivableId,

    @NotNull(message = "Vui lòng nhập số tiền thu.")
    @Positive(message = "Số tiền thu phải lớn hơn 0.")
    @Digits(
        integer = 13,
        fraction = 2,
        message = "Số tiền thu tối đa 13 chữ số phần nguyên và 2 chữ số thập phân."
    )
    BigDecimal amount,

    @NotBlank(message = "Vui lòng chọn hình thức thanh toán.")
    @Pattern(
        regexp = "CASH|BANK_TRANSFER|OTHER",
        message = "Hình thức thanh toán phải là CASH, BANK_TRANSFER hoặc OTHER."
    )
    String paymentMethod,

    @Size(
        max = 80,
        message = "Mã tham chiếu không được vượt quá 80 ký tự."
    )
    String referenceCode,

    @Size(
        max = 255,
        message = "Ghi chú không được vượt quá 255 ký tự."
    )
    String note,

    @NotBlank(message = "Khóa yêu cầu ghi thu không được để trống.")
    @Pattern(
        regexp = "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}",
        message = "Khóa yêu cầu ghi thu phải đúng định dạng UUID."
    )
    String requestId

) {
}