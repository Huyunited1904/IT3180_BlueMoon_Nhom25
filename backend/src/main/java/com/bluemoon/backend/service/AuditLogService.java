package com.bluemoon.backend.service;

import com.bluemoon.backend.config.BlueMoonUserPrincipal;
import com.bluemoon.backend.entity.AuditLog;
import com.bluemoon.backend.exception.ApiException;
import com.bluemoon.backend.repository.AuditLogRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
public class AuditLogService {

    private static final Set<String> SENSITIVE_KEYWORDS = Set.of(
        "password",
        "passwd",
        "hash",
        "secret",
        "token",
        "session",
        "cookie"
    );

    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    public AuditLogService(AuditLogRepository auditLogRepository, ObjectMapper objectMapper) {
        this.auditLogRepository = auditLogRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public AuditLog record(
        String action,
        String entityType,
        String entityId,
        String summary,
        Map<String, Object> details
    ) {
        return record(action, entityType, entityId, summary, null, details);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public AuditLog recordCancellation(
        String entityType,
        String entityId,
        String summary,
        String reason,
        Map<String, Object> details
    ) {
        return record("PAYMENT_CANCEL", entityType, entityId, summary, reason, details);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public AuditLog record(
        String action,
        String entityType,
        String entityId,
        String summary,
        String reason,
        Map<String, Object> details
    ) {
        BlueMoonUserPrincipal actor = requireAuthenticatedActor();

        String normalizedAction = requireNonBlank(action, "action");
        String normalizedEntityType = requireNonBlank(entityType, "entityType");
        String normalizedEntityId = requireNonBlank(entityId, "entityId");
        String normalizedSummary = requireNonBlank(summary, "summary");
        String normalizedReason = (reason == null || reason.isBlank()) ? null : reason.trim();

        if ("PAYMENT_CANCEL".equalsIgnoreCase(normalizedAction) && normalizedReason == null) {
            throw ApiException.validation(
                "Vui lòng nhập lý do hủy giao dịch.",
                Map.of("reason", "Lý do hủy giao dịch không được để trống.")
            );
        }

        AuditLog entry = new AuditLog();
        entry.setActorUserId(actor.getUserId());
        entry.setActorUsername(actor.getUsername());
        entry.setAction(normalizedAction);
        entry.setEntityType(normalizedEntityType);
        entry.setEntityId(normalizedEntityId);
        entry.setSummary(normalizedSummary);
        entry.setReason(normalizedReason);

        if (details != null && !details.isEmpty()) {
            Map<String, Object> sanitized = sanitizeMap(details);
            if (!sanitized.isEmpty()) {
                entry.setDetailsJson(objectMapper.writeValueAsString(sanitized));
            }
        }

        return auditLogRepository.saveAndFlush(entry);
    }

    private BlueMoonUserPrincipal requireAuthenticatedActor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
            || !authentication.isAuthenticated()
            || !(authentication.getPrincipal() instanceof BlueMoonUserPrincipal principal)) {
            throw ApiException.unauthorized("UNAUTHENTICATED", "Phiên đăng nhập không hợp lệ hoặc đã hết hạn.");
        }
        return principal;
    }

    private String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Trường nhật ký bắt buộc không được trống: " + fieldName);
        }
        return value.trim();
    }

    private Map<String, Object> sanitizeMap(Map<String, Object> input) {
        Map<String, Object> clean = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : input.entrySet()) {
            String key = entry.getKey();
            if (key == null || isSensitiveKey(key)) {
                continue;
            }
            clean.put(key, sanitizeValue(entry.getValue()));
        }
        return clean;
    }

    @SuppressWarnings("unchecked")
    private Object sanitizeValue(Object value) {
        if (value instanceof Map<?, ?> mapValue) {
            Map<String, Object> nested = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : mapValue.entrySet()) {
                if (entry.getKey() == null) {
                    continue;
                }
                String key = String.valueOf(entry.getKey());
                if (!isSensitiveKey(key)) {
                    nested.put(key, sanitizeValue(entry.getValue()));
                }
            }
            return nested;
        }
        if (value instanceof List<?> listValue) {
            List<Object> cleanList = new ArrayList<>(listValue.size());
            for (Object item : listValue) {
                cleanList.add(sanitizeValue(item));
            }
            return cleanList;
        }
        return value;
    }

    private boolean isSensitiveKey(String key) {
        String lower = key.toLowerCase(Locale.ROOT);
        for (String keyword : SENSITIVE_KEYWORDS) {
            if (lower.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}