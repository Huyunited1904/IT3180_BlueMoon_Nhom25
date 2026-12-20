package com.bluemoon.backend.dto;

import java.math.BigDecimal;

public record UpdateHouseholdRequest(
    String apartmentCode,
    String contactPhone,
    BigDecimal area
) {
}