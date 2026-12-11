package com.bluemoon.backend.dto;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record ApiErrorResponse(
    String code,
    String message,
    Map<String, String> fieldErrors
) {
    public ApiErrorResponse {
        fieldErrors = fieldErrors == null
            ? Collections.emptyMap()
            : Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors));
    }

    public static ApiErrorResponse of(String code, String message) {
        return new ApiErrorResponse(code, message, Collections.emptyMap());
    }

    public static ApiErrorResponse of(String code, String message, Map<String, String> fieldErrors) {
        return new ApiErrorResponse(code, message, fieldErrors);
    }
}