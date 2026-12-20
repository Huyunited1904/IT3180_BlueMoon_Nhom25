package com.bluemoon.backend.dto;

public record ResidenceHistoryEventResponse(
    Long eventId,
    String eventType,
    Long residentId,
    String residentCode,
    String fullName,
    Long householdId,
    String householdCode,
    String effectiveDate,
    String endDate
) {
}
