package com.bluemoon.backend.controller;

import com.bluemoon.backend.dto.TemporaryResidenceListResponse;
import com.bluemoon.backend.dto.TemporaryResidenceResponse;
import com.bluemoon.backend.service.TemporaryResidenceService;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/temporary-residences")
public class TemporaryResidenceController {

    private final TemporaryResidenceService temporaryResidenceService;

    public TemporaryResidenceController(TemporaryResidenceService temporaryResidenceService) {
        this.temporaryResidenceService = temporaryResidenceService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('RESIDENT_CHANGE_WRITE')")
    public ResponseEntity<TemporaryResidenceResponse> create(@RequestBody Map<String, Object> body) {
        TemporaryResidenceResponse response = temporaryResidenceService.create(body);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @PreAuthorize("hasAuthority('HOUSEHOLD_READ')")
    public ResponseEntity<TemporaryResidenceListResponse> list(
        @RequestParam(required = false) Long residentId,
        @RequestParam(required = false) Long householdId,
        @RequestParam(required = false) String recordType,
        @RequestParam(required = false) String fromDate,
        @RequestParam(required = false) String toDate,
        @RequestParam(required = false) Integer page,
        @RequestParam(required = false) Integer size
    ) {
        TemporaryResidenceListResponse response = temporaryResidenceService.list(
            residentId,
            householdId,
            recordType,
            fromDate,
            toDate,
            page,
            size
        );
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{registrationId}")
    @PreAuthorize("hasAuthority('HOUSEHOLD_READ')")
    public ResponseEntity<TemporaryResidenceResponse> getDetail(@PathVariable Long registrationId) {
        return ResponseEntity.ok(temporaryResidenceService.getDetail(registrationId));
    }

    @PutMapping("/{registrationId}")
    @PreAuthorize("hasAuthority('RESIDENT_CHANGE_WRITE')")
    public ResponseEntity<TemporaryResidenceResponse> update(
        @PathVariable Long registrationId,
        @RequestBody Map<String, Object> body
    ) {
        return ResponseEntity.ok(temporaryResidenceService.update(registrationId, body));
    }
}
