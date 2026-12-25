package com.example.portal.service;

import com.example.portal.model.dto.CaptchaResponse;
import com.example.portal.model.dto.LoginRequest;
import com.example.portal.model.dto.OAuthUserInfo;
import com.example.portal.model.dto.TokenResponse;

/**
 * OAuth 网关适配服务：门户不自行签发令牌，统一转发到 oauth-auth-service。
 */
public interface OAuthGatewayService {

    TokenResponse login(LoginRequest request);

    TokenResponse refresh(String refreshToken);

    CaptchaResponse captcha();

    OAuthUserInfo currentUser(String authorization);

    void logout(String authorization, String refreshToken);
}
