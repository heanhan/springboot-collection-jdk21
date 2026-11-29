package com.example.oauth.oauth2;

import lombok.Data;

import java.io.Serializable;

/**
 * 授权码携带信息（Redis 存储，JSON 序列化）
 * <p>
 * key 为 oauth:code:{code}，TTL 由 oauth.code-expire 控制，换取令牌时删除保证一次性。
 */
@Data
public class OAuthCodeInfo implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 授权码 */
    private String code;

    /** 授权用户 ID */
    private Long userId;

    /** 客户端标识 */
    private String clientId;

    /** 授权时校验通过的回调地址（换令牌时必须一致） */
    private String redirectUri;

    /** 授权范围（空格分隔） */
    private String scope;

    /** PKCE 挑战值（可空） */
    private String codeChallenge;

    /** PKCE 挑战算法（当前仅支持 S256） */
    private String codeChallengeMethod;

    /** OIDC 授权请求中的 nonce（可空，换取令牌时原样写入 ID Token） */
    private String nonce;
}