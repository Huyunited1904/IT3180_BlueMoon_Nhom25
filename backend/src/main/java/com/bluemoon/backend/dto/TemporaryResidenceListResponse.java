package com.bluemoon.backend.dto;

import java.util.List;

public record TemporaryResidenceListResponse(
    List<TemporaryResidenceResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages
) {
}
