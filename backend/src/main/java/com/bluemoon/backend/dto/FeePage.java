package com.bluemoon.backend.dto;

import java.util.List;
import org.springframework.data.domain.Page;

public record FeePage<T>(List<T> items, int page, int size, long totalElements, int totalPages) {
    public static <T> FeePage<T> from(Page<T> result) {
        return new FeePage<>(result.getContent(), result.getNumber(), result.getSize(),
            result.getTotalElements(), result.getTotalPages());
    }
}
