package com.bluemoon.backend.dto;

public record TemporaryResidenceResponse(
    Long id,
    Long residentId,
    String residentCode,
    String residentFullName,
    Long householdId,
    String householdCode,
    String apartmentCode,
    String recordType,
    String startDate,
    String endDate,
    String locationAddress,
    String reason,
    Long version
) {
}
