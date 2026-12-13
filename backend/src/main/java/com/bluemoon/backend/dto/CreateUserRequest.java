package com.bluemoon.backend.dto;

public record CreateUserRequest(
    String username,
    String password,
    String role,
    String fullName,
    String phone
) {
}