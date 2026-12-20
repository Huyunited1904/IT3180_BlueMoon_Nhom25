package com.bluemoon.backend.dto;

import com.bluemoon.backend.entity.TemporaryRecordType;
import java.time.LocalDate;

public record TemporaryResidenceView(
    Long id,
    Long residentId,
    String residentCode,
    String residentFullName,
    Long householdId,
    String householdCode,
    String apartmentCode,
    TemporaryRecordType recordType,
    LocalDate startDate,
    LocalDate endDate,
    String locationAddress,
    String reason,
    Long version
) {
    public TemporaryResidenceResponse toResponse() {
        return new TemporaryResidenceResponse(
            id,
            residentId,
            residentCode,
            residentFullName,
            householdId,
            householdCode,
            apartmentCode,
            recordType.getApiValue(),
            startDate != null ? startDate.toString() : null,
            endDate != null ? endDate.toString() : null,
            locationAddress,
            reason,
            version
        );
    }
}
