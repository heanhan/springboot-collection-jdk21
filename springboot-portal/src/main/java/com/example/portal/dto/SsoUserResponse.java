package com.example.portal.dto;

import java.time.Instant;
import java.util.Set;

public record SsoUserResponse(
        Long userId,
        String username,
        String nickname,
        Set<String> roles,
        Set<String> permissions,
        Long appId,
        Instant issuedAt,
        Instant expiresAt
) {
}
