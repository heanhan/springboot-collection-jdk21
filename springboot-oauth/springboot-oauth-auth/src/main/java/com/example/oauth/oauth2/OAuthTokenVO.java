package com.example.oauth.oauth2;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

/**
 * OAuth2 标准令牌响应（RFC 6749 Section 5.1）
 * <p>
 * 字段名按协议要求使用下划线风格：access_token / token_type / expires_in / refresh_token / scope / id_token
 */
@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OAuthTokenVO {

    /** 访问令牌（JWT，RS256 签名） */
    @JsonProperty("access_token")
    private String accessToken;

    /** 令牌类型，固定 Bearer */
    @JsonProperty("token_type")
    private String tokenType;

    /** 访问令牌有效期（秒） */
    @JsonProperty("expires_in")
    private Long expiresIn;

    /** 刷新令牌（client_credentials 模式无此字段） */
    @JsonProperty("refresh_token")
    private String refreshToken;

    /** 授权范围（空格分隔） */
    private String scope;

    /** OIDC ID Token（仅授权范围含 openid 时返回，JWT，RS256 签名） */
    @JsonProperty("id_token")
    private String idToken;
}