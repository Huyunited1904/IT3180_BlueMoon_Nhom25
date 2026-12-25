package com.bluemoon.backend.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateReceivableRequest(

    @NotNull(message = "Vui lòng chọn hộ gia đình.")
    @Positive(message = "ID hộ gia đình phải là số nguyên dương.")
    Long householdId,

    @NotNull(message = "Vui lòng chọn khoản thu.")
    @Positive(message = "ID khoản thu phải là số nguyên dương.")
    Long feeId,

    @NotNull(message = "Vui lòng chọn kỳ thu.")
    @Positive(message = "ID kỳ thu phải là số nguyên dương.")
    Long periodId,

    @Size(max = 255, message = "Ghi chú không được vượt quá 255 ký tự.")
    String note

) {
}