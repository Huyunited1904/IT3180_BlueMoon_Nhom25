package com.bluemoon.backend.dto;

import com.bluemoon.backend.entity.RelationshipToHead;

public record ResidentResponse(
    Long id,
    String residentCode,
    String fullName,
    Long householdId,
    String householdCode,
    String relationshipToHead
) {
    public ResidentResponse(
        Long id,
        String residentCode,
        String fullName,
        Long householdId,
        String householdCode,
        RelationshipToHead relationshipToHead
    ) {
        this(
            id,
            residentCode,
            fullName,
            householdId,
            householdCode,
            relationshipToHead == null ? null : relationshipToHead.name()
        );
    }
}