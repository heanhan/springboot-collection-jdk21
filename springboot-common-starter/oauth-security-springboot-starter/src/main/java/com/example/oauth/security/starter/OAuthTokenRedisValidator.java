package com.example.oauth.security.starter;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Redis 登录态二次校验：与授权中心共享 Redis，
 * 校验 oauth:access:{userId}:{jti} 仍存在（支持服务端踢人 / 登出即失效）。
 */
public class OAuthTokenRedisValidator implements OAuth2TokenValidator<Jwt> {

    private final StringRedisTemplate redisTemplate;

    public OAuthTokenRedisValidator(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt token) {
        String userId = token.getClaimAsString("userId");
        String jti = token.getId();
        if (userId == null || jti == null) {
            return invalid("令牌缺少用户标识");
        }
        if (!Boolean.TRUE.equals(redisTemplate.hasKey("oauth:access:" + userId + ":" + jti))) {
            return invalid("登录状态已失效");
        }
        return OAuth2TokenValidatorResult.success();
    }

    private OAuth2TokenValidatorResult invalid(String message) {
        return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", message, null));
    }
}