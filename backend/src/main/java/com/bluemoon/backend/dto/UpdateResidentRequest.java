package com.bluemoon.backend.dto;

import com.bluemoon.backend.entity.RelationshipToHead;

public record UpdateResidentRequest(
    String fullName,
    RelationshipToHead relationshipToHead
) {
}