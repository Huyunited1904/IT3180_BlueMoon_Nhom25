package com.bluemoon.backend.dto;

public record LoginRequest(
    String username,
    String password
) {
}