package com.example.portal.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Set;

/**
 * 写入 Redis 的一次性 SSO 票据主体，序列化后由目标应用回查。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SsoUserResponse {

    private Long userId;

    private String username;

    private String nickname;

    private Set<String> roles;

    private Set<String> permissions;

    private Long appId;

    private Instant issuedAt;

    private Instant expiresAt;
}
