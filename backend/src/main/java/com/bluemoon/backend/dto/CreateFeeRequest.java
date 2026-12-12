package com.bluemoon.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateFeeRequest(

    @NotBlank(message = "Mã khoản thu không được để trống.")
    @Size(max = 30, message = "Mã khoản thu không được vượt quá 30 ký tự.")
    String code,

    @NotBlank(message = "Tên khoản thu không được để trống.")
    @Size(max = 120, message = "Tên khoản thu không được vượt quá 120 ký tự.")
    String name,

    @NotBlank(message = "Loại khoản thu không được để trống.")
    String type,

    @NotBlank(message = "Cách tính không được để trống.")
    String calculationMethod,

    @Size(max = 255, message = "Mô tả không được vượt quá 255 ký tự.")
    String description

) {}