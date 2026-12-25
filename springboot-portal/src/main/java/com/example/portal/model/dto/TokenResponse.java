package com.example.portal.model.dto;

import lombok.Data;

/**
 * OAuth 网关令牌接口原始返回。
 */
@Data
public class TokenResponse {

    private String accessToken;

    private String refreshToken;

    private String tokenType;

    private Long accessExpiresIn;

    private Long refreshExpiresIn;
}
