package com.bluemoon.backend.dto;

import java.util.List;

public record ResidenceHistoryListResponse(
    List<ResidenceHistoryEventResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages
) {
}
