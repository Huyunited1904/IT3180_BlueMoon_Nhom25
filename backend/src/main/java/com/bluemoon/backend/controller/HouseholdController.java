package com.bluemoon.backend.controller;

import com.bluemoon.backend.dto.HouseholdDetailResponse;
import com.bluemoon.backend.dto.HouseholdResponse;
import com.bluemoon.backend.dto.PageResponse;
import com.bluemoon.backend.service.HouseholdService;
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
@RequestMapping("/api/households")
public class HouseholdController {

    private final HouseholdService householdService;

    public HouseholdController(HouseholdService householdService) {
        this.householdService = householdService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('HOUSEHOLD_READ')")
    public ResponseEntity<PageResponse<HouseholdResponse>> listHouseholds(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String apartmentCode,
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(householdService.listHouseholds(keyword, apartmentCode, status, page, size));
    }

    @GetMapping("/{householdId}")
    @PreAuthorize("hasAuthority('HOUSEHOLD_READ')")
    public ResponseEntity<HouseholdDetailResponse> getHouseholdDetail(
        @PathVariable Long householdId
    ) {
        return ResponseEntity.ok(householdService.getHouseholdDetail(householdId));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('HOUSEHOLD_WRITE')")
    public ResponseEntity<HouseholdResponse> createHousehold(
        @RequestBody(required = false) Map<String, Object> requestBody
    ) {
        HouseholdResponse created = householdService.createHousehold(requestBody);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{householdId}")
    @PreAuthorize("hasAuthority('HOUSEHOLD_WRITE')")
    public ResponseEntity<HouseholdResponse> updateHousehold(
        @PathVariable Long householdId,
        @RequestBody(required = false) Map<String, Object> requestBody
    ) {
        return ResponseEntity.ok(householdService.updateHousehold(householdId, requestBody));
    }
}