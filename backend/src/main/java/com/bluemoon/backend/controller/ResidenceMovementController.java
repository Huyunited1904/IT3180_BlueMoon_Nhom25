package com.bluemoon.backend.controller;

import com.bluemoon.backend.dto.MoveInRequest;
import com.bluemoon.backend.dto.MoveInResponse;
import com.bluemoon.backend.dto.MoveOutRequest;
import com.bluemoon.backend.dto.MoveOutResponse;
import com.bluemoon.backend.service.ResidenceMovementService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/residents")
public class ResidenceMovementController {

    private final ResidenceMovementService residenceMovementService;

    public ResidenceMovementController(ResidenceMovementService residenceMovementService) {
        this.residenceMovementService = residenceMovementService;
    }

    @PostMapping("/{residentId}/move-ins")
    @PreAuthorize("hasAuthority('RESIDENT_CHANGE_WRITE')")
    public ResponseEntity<MoveInResponse> recordMoveIn(
        @PathVariable Long residentId,
        @RequestBody MoveInRequest request
    ) {
        MoveInResponse response = residenceMovementService.recordMoveIn(residentId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{residentId}/move-outs")
    @PreAuthorize("hasAuthority('RESIDENT_CHANGE_WRITE')")
    public ResponseEntity<MoveOutResponse> recordMoveOut(
        @PathVariable Long residentId,
        @RequestBody MoveOutRequest request
    ) {
        MoveOutResponse response = residenceMovementService.recordMoveOut(residentId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
