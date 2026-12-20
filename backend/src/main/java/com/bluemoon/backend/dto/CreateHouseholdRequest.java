package com.bluemoon.backend.dto;

import java.math.BigDecimal;

public record CreateHouseholdRequest(
    String householdCode,
    String apartmentCode,
    String contactPhone,
    BigDecimal area
) {
}