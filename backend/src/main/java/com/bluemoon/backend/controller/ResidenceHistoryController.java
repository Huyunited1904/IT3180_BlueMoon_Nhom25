package com.bluemoon.backend.controller;

import com.bluemoon.backend.dto.ResidenceHistoryListResponse;
import com.bluemoon.backend.service.ResidenceHistoryService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ResidenceHistoryController {

    private final ResidenceHistoryService residenceHistoryService;

    public ResidenceHistoryController(ResidenceHistoryService residenceHistoryService) {
        this.residenceHistoryService = residenceHistoryService;
    }

    @GetMapping("/residents/{residentId}/residence-history")
    @PreAuthorize("hasAuthority('HOUSEHOLD_READ')")
    public ResponseEntity<ResidenceHistoryListResponse> getByResident(
        @PathVariable Long residentId,
        @RequestParam(required = false) String eventType,
        @RequestParam(required = false) String fromDate,
        @RequestParam(required = false) String toDate,
        @RequestParam(required = false) Integer page,
        @RequestParam(required = false) Integer size
    ) {
        return ResponseEntity.ok(
            residenceHistoryService.getByResident(residentId, eventType, fromDate, toDate, page, size)
        );
    }

    @GetMapping("/households/{householdId}/residence-history")
    @PreAuthorize("hasAuthority('HOUSEHOLD_READ')")
    public ResponseEntity<ResidenceHistoryListResponse> getByHousehold(
        @PathVariable Long householdId,
        @RequestParam(required = false) String eventType,
        @RequestParam(required = false) String fromDate,
        @RequestParam(required = false) String toDate,
        @RequestParam(required = false) Integer page,
        @RequestParam(required = false) Integer size
    ) {
        return ResponseEntity.ok(
            residenceHistoryService.getByHousehold(householdId, eventType, fromDate, toDate, page, size)
        );
    }
}
