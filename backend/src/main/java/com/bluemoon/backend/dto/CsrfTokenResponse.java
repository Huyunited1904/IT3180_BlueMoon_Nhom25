package com.bluemoon.backend.dto;

public record CsrfTokenResponse(
    String headerName,
    String token
) {
}