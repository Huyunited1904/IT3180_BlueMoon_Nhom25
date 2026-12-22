package com.bluemoon.backend.dto;

import java.math.BigDecimal;
import java.util.List;

public record HouseholdDetailResponse(
    Long id,
    String householdCode,
    String apartmentCode,
    String headOfHouseholdName,
    String contactPhone,
    BigDecimal area,
    String status,
    List<MemberItem> members
) {
    public record MemberItem(
        Long id,
        String residentCode,
        String fullName,
        String relationshipToHead
    ) {
    }
}