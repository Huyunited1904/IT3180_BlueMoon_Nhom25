package com.bluemoon.backend.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateFeePeriodRequest(

    @NotBlank(message = "Mã kỳ không được để trống.")
    @Size(max = 30, message = "Mã kỳ không được vượt quá 30 ký tự.")
    String code,

    @NotBlank(message = "Tên kỳ không được để trống.")
    @Size(max = 120, message = "Tên kỳ không được vượt quá 120 ký tự.")
    String name,

    @NotNull(message = "Ngày bắt đầu không được để trống.")
    LocalDate startDate,

    @NotNull(message = "Ngày kết thúc không được để trống.")
    LocalDate endDate,

    @NotNull(message = "Hạn đóng không được để trống.")
    LocalDate dueDate,

    @Positive(message = "Đơn giá phải lớn hơn 0.")
    @Digits(
        integer = 13,
        fraction = 2,
        message = "Đơn giá tối đa 13 chữ số phần nguyên và 2 chữ số thập phân."
    )
    BigDecimal unitPrice,

    @Size(max = 30, message = "Đơn vị tính không được vượt quá 30 ký tự.")
    String unit,

    String status

) {}