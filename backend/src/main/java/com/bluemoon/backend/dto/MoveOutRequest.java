package com.bluemoon.backend.dto;

public record MoveOutRequest(
    Long householdId,
    String effectiveDate,
    String note
) {
}
