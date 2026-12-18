package com.bluemoon.backend.dto;

import java.util.List;

public record UserProfileResponse(
    Long id,
    String username,
    String fullName,
    String phone,
    String role,
    List<String> permissions
) {
}