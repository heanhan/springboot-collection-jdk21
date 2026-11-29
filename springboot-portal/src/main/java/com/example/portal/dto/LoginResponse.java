package com.example.portal.dto;

public record LoginResponse(
        String accessToken,
        String tokenType,
        Long accessExpiresIn,
        Long refreshExpiresIn
) {
    public static LoginResponse from(TokenResponse token) {
        return new LoginResponse(
                token.accessToken(), token.tokenType(),
                token.accessExpiresIn(), token.refreshExpiresIn());
    }
}
