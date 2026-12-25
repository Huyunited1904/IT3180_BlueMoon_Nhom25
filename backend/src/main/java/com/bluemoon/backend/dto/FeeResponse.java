package com.bluemoon.backend.dto;

public record FeeResponse(
    Long id,
    String code,
    String name,
    String type,
    String calculationMethod,
    boolean active,
    String description
) {}