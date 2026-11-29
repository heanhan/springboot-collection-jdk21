package com.example.portal.dto;

public record TokenResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        Long accessExpiresIn,
        Long refreshExpiresIn
) {
}
