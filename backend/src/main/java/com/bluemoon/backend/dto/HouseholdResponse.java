package com.bluemoon.backend.dto;

import java.math.BigDecimal;

public record HouseholdResponse(
    Long id,
    String householdCode,
    String apartmentCode,
    String headOfHouseholdName,
    String contactPhone,
    BigDecimal area,
    String status
) {
}