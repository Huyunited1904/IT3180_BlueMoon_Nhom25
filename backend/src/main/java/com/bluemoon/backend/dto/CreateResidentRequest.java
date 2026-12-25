package com.bluemoon.backend.dto;

import com.bluemoon.backend.entity.RelationshipToHead;
import java.time.LocalDate;

public record CreateResidentRequest(
    String residentCode,
    String fullName,
    Long householdId,
    RelationshipToHead relationshipToHead,
    LocalDate moveInDate
) {
}