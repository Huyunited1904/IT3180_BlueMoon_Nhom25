package com.bluemoon.backend.dto;

import java.util.Optional;

public enum ResidenceEventType {
    MOVE_IN,
    MOVE_OUT,
    TEMPORARY_RESIDENCE,
    TEMPORARY_ABSENCE;

    public static Optional<ResidenceEventType> fromApiValue(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String trimmed = value.trim();
        for (ResidenceEventType type : values()) {
            if (type.name().equals(trimmed)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
