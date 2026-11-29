package com.example.portal.dto;

import java.time.Instant;
import java.util.Set;

public record OAuthUserInfo(
        Long userId,
        String username,
        String nickname,
        String avatar,
        String email,
        String phone,
        Set<String> roles,
        Set<String> permissions,
        Instant loginTime
) {
}
