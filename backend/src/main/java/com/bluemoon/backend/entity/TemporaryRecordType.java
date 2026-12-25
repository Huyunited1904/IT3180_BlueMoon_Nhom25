package com.bluemoon.backend.entity;

import java.util.Optional;

public enum TemporaryRecordType {
    TAM_TRU("TEMPORARY_RESIDENCE"),
    TAM_VANG("TEMPORARY_ABSENCE");

    private final String apiValue;

    TemporaryRecordType(String apiValue) {
        this.apiValue = apiValue;
    }

    public String getApiValue() {
        return apiValue;
    }

    public static Optional<TemporaryRecordType> fromApiValue(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String trimmed = value.trim();
        for (TemporaryRecordType type : values()) {
            if (type.apiValue.equals(trimmed)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
