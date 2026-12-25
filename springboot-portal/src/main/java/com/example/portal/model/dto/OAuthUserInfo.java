package com.example.portal.model.dto;

import lombok.Data;

import java.time.Instant;
import java.util.Set;

/**
 * OAuth 网关返回的当前用户信息。
 */
@Data
public class OAuthUserInfo {

    private Long userId;

    private String username;

    private String nickname;

    private String avatar;

    private String email;

    private String phone;

    private Set<String> roles;

    private Set<String> permissions;

    private Instant loginTime;
}
