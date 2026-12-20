package com.bluemoon.backend.dto;

import com.bluemoon.backend.entity.HouseholdStatus;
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
    public HouseholdResponse(
        Long id,
        String householdCode,
        String apartmentCode,
        String headOfHouseholdName,
        String contactPhone,
        BigDecimal area,
        HouseholdStatus status
    ) {
        this(
            id,
            householdCode,
            apartmentCode,
            headOfHouseholdName,
            contactPhone,
            area,
            status == null ? null : status.name()
        );
    }
}