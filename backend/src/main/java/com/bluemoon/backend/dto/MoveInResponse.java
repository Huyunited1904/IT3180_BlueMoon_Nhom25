package com.bluemoon.backend.dto;

public record MoveInResponse(
    Long eventId,
    String eventType,
    Long residentId,
    Long householdId,
    String effectiveDate,
    String relationshipToHead,
    String note
) {
}
