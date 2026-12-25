package com.bluemoon.backend.controller;

import com.bluemoon.backend.config.BlueMoonUserPrincipal;
import com.bluemoon.backend.dto.PageResponse;
import com.bluemoon.backend.dto.ResidentDetailResponse;
import com.bluemoon.backend.dto.ResidentResponse;
import com.bluemoon.backend.service.ResidentService;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/residents")
public class ResidentController {

    private final ResidentService residentService;

    public ResidentController(ResidentService residentService) {
        this.residentService = residentService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('HOUSEHOLD_READ')")
    public ResponseEntity<PageResponse<ResidentResponse>> listResidents(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) Long householdId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(residentService.listResidents(keyword, householdId, page, size));
    }

    @GetMapping("/{residentId}")
    @PreAuthorize("hasAuthority('HOUSEHOLD_READ')")
    public ResponseEntity<ResidentDetailResponse> getResidentDetail(
        @PathVariable Long residentId
    ) {
        return ResponseEntity.ok(residentService.getResidentDetail(residentId));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('HOUSEHOLD_WRITE')")
    public ResponseEntity<ResidentResponse> createResident(
        @AuthenticationPrincipal BlueMoonUserPrincipal principal,
        @RequestBody(required = false) Map<String, Object> requestBody
    ) {
        ResidentResponse created = residentService.createResident(requestBody, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{residentId}")
    @PreAuthorize("hasAuthority('HOUSEHOLD_WRITE')")
    public ResponseEntity<ResidentResponse> updateResident(
        @PathVariable Long residentId,
        @AuthenticationPrincipal BlueMoonUserPrincipal principal,
        @RequestBody(required = false) Map<String, Object> requestBody
    ) {
        return ResponseEntity.ok(residentService.updateResident(residentId, requestBody, principal));
    }
}