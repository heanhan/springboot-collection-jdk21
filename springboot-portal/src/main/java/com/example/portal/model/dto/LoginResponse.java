package com.example.portal.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 返回给门户前端的令牌信息（不含 refresh token，refresh token 走 HttpOnly Cookie）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponse {

    private String accessToken;

    private String tokenType;

    private Long accessExpiresIn;

    private Long refreshExpiresIn;

    public static LoginResponse from(TokenResponse token) {
        return new LoginResponse(
                token.getAccessToken(), token.getTokenType(),
                token.getAccessExpiresIn(), token.getRefreshExpiresIn());
    }
}
