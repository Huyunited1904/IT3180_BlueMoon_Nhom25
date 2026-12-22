package com.bluemoon.backend.dto;

public record MoveOutResponse(
    Long eventId,
    String eventType,
    Long residentId,
    Long householdId,
    String effectiveDate,
    String note
) {
}
