package com.bluemoon.backend.dto;

import java.time.Instant;

public record AuditLogResponse(
    Long id,
    Long actorUserId,
    String actorUsername,
    String action,
    String entityType,
    String entityId,
    String summary,
    String reason,
    String detailsJson,
    Instant createdAt
) {
}