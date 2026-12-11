package com.bluemoon.backend.controller;

import com.bluemoon.backend.dto.AuditLogResponse;
import com.bluemoon.backend.repository.AuditLogRepository;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/audit-logs")
public class AuditLogController {

    private final AuditLogRepository auditLogRepository;

    public AuditLogController(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('AUDIT_LOG_VIEW')")
    public ResponseEntity<List<AuditLogResponse>> listRecent() {
        List<AuditLogResponse> logs = auditLogRepository.findTop50ByOrderByCreatedAtDescIdDesc().stream()
            .map(entry -> new AuditLogResponse(
                entry.getId(),
                entry.getActorUserId(),
                entry.getActorUsername(),
                entry.getAction(),
                entry.getEntityType(),
                entry.getEntityId(),
                entry.getSummary(),
                entry.getReason(),
                entry.getDetailsJson(),
                entry.getCreatedAt()
            ))
            .toList();
        return ResponseEntity.ok(logs);
    }
}