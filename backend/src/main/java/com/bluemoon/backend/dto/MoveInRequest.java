package com.bluemoon.backend.dto;

public record MoveInRequest(
    Long householdId,
    String effectiveDate,
    String relationshipToHead,
    String note
) {
}
