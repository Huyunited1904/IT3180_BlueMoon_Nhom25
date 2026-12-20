package com.bluemoon.backend.dto;

public record ResidentDetailResponse(
    Long id,
    String residentCode,
    String fullName,
    String relationshipToHead,
    HouseholdSummary household
) {
    public record HouseholdSummary(
        Long id,
        String householdCode,
        String apartmentCode
    ) {
    }
}