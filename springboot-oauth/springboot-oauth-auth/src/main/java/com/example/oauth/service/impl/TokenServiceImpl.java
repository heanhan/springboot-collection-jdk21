package com.example.oauth.service.impl;

import com.example.oauth.config.JwtProperties;
import com.example.oauth.config.RsaKeyProvider;
import com.example.oauth.common.util.AtomicRedisOps;
import com.example.oauth.security.SecurityUser;
import com.example.oauth.service.TokenService;
import com.example.oauth.vo.TokenVO;
import io.jsonwebtoken.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * 双 Token 服务实现
 * <p>
 * 核心机制：
 * 1. Access Token（JWT，默认 30 分钟）—— 用于接口访问
 * 2. Refresh Token（JWT，默认 7 天）—— 用于静默续签
 * 3. 所有 Token 均存储在 Redis（带 TTL）
 * 4. 支持滑动续期：Refresh Token 有效即可换取新 Access Token
 * 5. 登出时 Access Token 和 Refresh Token 均加入黑名单
 */
@Slf4j
@Service
public class TokenServiceImpl implements TokenService {

    /** Redis Key 前缀 */
    private static final String ACCESS_KEY_PREFIX = "oauth:access:";
    private static final String REFRESH_KEY_PREFIX = "oauth:refresh:";
    private static final String BLACKLIST_KEY_PREFIX = "oauth:blacklist:";
    private static final String USER_INFO_KEY_PREFIX = "oauth:user:";
    private static final String CLIENT_KEY_PREFIX = "oauth:client:";

    /** Token 类型 */
    private static final String TOKEN_TYPE_ACCESS = "access";
    private static final String TOKEN_TYPE_REFRESH = "refresh";
    private static final String TOKEN_TYPE_CLIENT = "client";
    /** ID Token 类型标记（OIDC，仅用于区分令牌用途，不作为访问令牌使用） */
    private static final String TOKEN_TYPE_ID = "id";

    /** 滑动续期阈值（Refresh Token 剩余有效期不足 1 天时自动刷新） */
    private static final long REFRESH_SLIDING_THRESHOLD_MS = 24 * 60 * 60 * 1000L;

    private final JwtProperties jwtProperties;
    private final RedisTemplate<String, Object> redisTemplate;
    private final RsaKeyProvider rsaKeyProvider;

    public TokenServiceImpl(JwtProperties jwtProperties, RedisTemplate<String, Object> redisTemplate,
                            RsaKeyProvider rsaKeyProvider) {
        this.jwtProperties = jwtProperties;
        this.redisTemplate = redisTemplate;
        this.rsaKeyProvider = rsaKeyProvider;
    }

    // ==================== 生成 Token ====================

    @Override
    public TokenVO generateDualToken(SecurityUser securityUser) {
        return generateDualToken(securityUser, null, null);
    }

    @Override
    public TokenVO generateDualToken(SecurityUser securityUser, String clientId, Collection<String> scopes) {
        String accessToken = generateToken(securityUser, TOKEN_TYPE_ACCESS, jwtProperties.getAccessExpire(), clientId, scopes);
        String refreshToken = generateToken(securityUser, TOKEN_TYPE_REFRESH, jwtProperties.getRefreshExpire(), clientId, scopes);

        // 存储到 Redis（带 TTL）
        String accessKey = ACCESS_KEY_PREFIX + securityUser.getUserId() + ":" + getTokenId(accessToken);
        redisTemplate.opsForValue().set(accessKey, accessToken, jwtProperties.getAccessExpire(), TimeUnit.SECONDS);

        String refreshKey = REFRESH_KEY_PREFIX + securityUser.getUserId() + ":" + getTokenId(refreshToken);
        redisTemplate.opsForValue().set(refreshKey, refreshToken, jwtProperties.getRefreshExpire(), TimeUnit.SECONDS);

        // 缓存用户信息
        cacheUserInfo(securityUser);

        log.info("用户 [{}] 生成双 Token 成功", securityUser.getUsername());
        return TokenVO.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .accessExpiresIn(jwtProperties.getAccessExpire())
                .refreshExpiresIn(jwtProperties.getRefreshExpire())
                .build();
    }

    // ==================== 校验 Access Token ====================

    @Override
    public TokenVO generateClientToken(String clientId, Collection<String> scopes, long expireSeconds) {
        long ttl = expireSeconds > 0 ? expireSeconds : jwtProperties.getAccessExpire();
        Date now = new Date();
        Date expiration = new Date(now.getTime() + ttl * 1000);
        String jti = UUID.randomUUID().toString().replace("-", "");

        JwtBuilder builder = Jwts.builder()
                .setId(jti)
                .setSubject(clientId)
                .claim("clientId", clientId)
                .claim("scopes", scopes)
                .claim("tokenType", TOKEN_TYPE_CLIENT)
                .setIssuedAt(now)
                .setExpiration(expiration);
        applyIssuerAndAudience(builder, clientId);
        String token = builder.signWith(rsaKeyProvider.getPrivateKey(), Jwts.SIG.RS256).compact();

        // 存储到 Redis（带 TTL），便于服务端追踪/吊销
        String key = CLIENT_KEY_PREFIX + clientId + ":" + jti;
        redisTemplate.opsForValue().set(key, token, ttl, TimeUnit.SECONDS);

        log.info("客户端 [{}] 生成令牌成功", clientId);
        return TokenVO.builder()
                .accessToken(token)
                .tokenType("Bearer")
                .accessExpiresIn(ttl)
                .build();
    }

    @Override
    public SecurityUser validateAccessToken(String token) {
        if (!StringUtils.hasText(token)) {
            return null;
        }

        // 去除 Bearer 前缀
        token = removePrefix(token);

        // 检查黑名单
        if (isBlacklisted(token)) {
            log.warn("Token 已在黑名单中");
            return null;
        }

        try {
            Claims claims = Jwts.parser()
                    .verifyWith(rsaKeyProvider.getPublicKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            String tokenType = claims.get("tokenType", String.class);
            if (!TOKEN_TYPE_ACCESS.equals(tokenType)) {
                log.warn("Token 类型不匹配，期望 access，实际 {}", tokenType);
                return null;
            }

            // Redis 二次校验
            Long userId = claims.get("userId", Long.class);
            String jti = claims.getId();
            String accessKey = ACCESS_KEY_PREFIX + userId + ":" + jti;
            Object stored = redisTemplate.opsForValue().get(accessKey);
            if (stored == null) {
                log.warn("Token 在 Redis 中不存在，可能已过期或被踢出");
                return null;
            }

            return buildSecurityUserFromClaims(claims);
        } catch (ExpiredJwtException e) {
            log.warn("Access Token 已过期: {}", e.getMessage());
        } catch (JwtException e) {
            log.warn("Access Token 解析失败: {}", e.getMessage());
        }
        return null;
    }

    // ==================== 刷新 Token（滑动续期） ====================

    @Override
    public TokenVO refreshAccessToken(String refreshToken) {
        if (!StringUtils.hasText(refreshToken)) {
            return null;
        }

        refreshToken = removePrefix(refreshToken);

        // 检查黑名单
        if (isBlacklisted(refreshToken)) {
            log.warn("Refresh Token 已在黑名单中");
            return null;
        }

        try {
            Claims claims = Jwts.parser()
                    .verifyWith(rsaKeyProvider.getPublicKey())
                    .build()
                    .parseSignedClaims(refreshToken)
                    .getPayload();

            String tokenType = claims.get("tokenType", String.class);
            if (!TOKEN_TYPE_REFRESH.equals(tokenType)) {
                log.warn("Token 类型不匹配，期望 refresh，实际 {}", tokenType);
                return null;
            }

            // Redis 二次校验：原子读取并删除（读取即作废），并发重放时只有一个请求能拿到值
            Long userId = claims.get("userId", Long.class);
            String jti = claims.getId();
            String refreshKey = REFRESH_KEY_PREFIX + userId + ":" + jti;
            Object stored = AtomicRedisOps.getAndDelete(redisTemplate, refreshKey);
            if (stored == null) {
                log.warn("Refresh Token 在 Redis 中不存在或已被使用");
                return null;
            }

            // 构建用户信息
            SecurityUser securityUser = buildSecurityUserFromClaims(claims);

            // 将旧 Refresh Token 加入黑名单（Redis 中的记录已在原子读取时删除）
            blacklistToken(refreshToken, jwtProperties.getRefreshExpire());

            // 保留原 client_id / scope claim（OAuth2 授权码模式签发的令牌）
            String clientId = claims.get("client_id", String.class);
            String scope = claims.get("scope", String.class);
            Collection<String> scopes = StringUtils.hasText(scope)
                    ? Arrays.asList(scope.split(" ")) : null;

            // 生成新的双 Token（滑动续期：同时刷新 Refresh Token）
            TokenVO newTokens = generateDualToken(securityUser, clientId, scopes);
            log.info("用户 [{}] 刷新 Token 成功", securityUser.getUsername());
            return newTokens;

        } catch (ExpiredJwtException e) {
            log.warn("Refresh Token 已过期: {}", e.getMessage());
        } catch (JwtException e) {
            log.warn("Refresh Token 解析失败: {}", e.getMessage());
        }
        return null;
    }

    // ==================== 黑名单 ====================

    @Override
    public void blacklistTokens(String accessToken, String refreshToken) {
        if (StringUtils.hasText(accessToken)) {
            accessToken = removePrefix(accessToken);
            Long remaining = getRemainingExpiration(accessToken);
            if (remaining != null && remaining > 0) {
                blacklistToken(accessToken, remaining);
            }
            // 从 Redis 中删除
            removeFromRedis(accessToken, TOKEN_TYPE_ACCESS);
        }

        if (StringUtils.hasText(refreshToken)) {
            refreshToken = removePrefix(refreshToken);
            Long remaining = getRemainingExpiration(refreshToken);
            if (remaining != null && remaining > 0) {
                blacklistToken(refreshToken, remaining);
            }
            // 从 Redis 中删除
            removeFromRedis(refreshToken, TOKEN_TYPE_REFRESH);
        }

        log.info("Token 已加入黑名单");
    }

    @Override
    public boolean isBlacklisted(String token) {
        if (!StringUtils.hasText(token)) {
            return false;
        }
        token = removePrefix(token);
        String blacklistKey = blacklistKey(token);
        return Boolean.TRUE.equals(redisTemplate.hasKey(blacklistKey));
    }

    // ==================== 解析 Token ====================

    @Override
    public Map<String, Object> parseToken(String token) {
        if (!StringUtils.hasText(token)) {
            return null;
        }
        token = removePrefix(token);
        try {
            return Jwts.parser()
                    .verifyWith(rsaKeyProvider.getPublicKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (JwtException e) {
            log.warn("Token 解析失败: {}", e.getMessage());
            return null;
        }
    }

    // ==================== 用户信息缓存 ====================

    @Override
    public void cacheUserInfo(SecurityUser securityUser) {
        String key = USER_INFO_KEY_PREFIX + securityUser.getUserId();
        redisTemplate.opsForValue().set(key, securityUser, jwtProperties.getAccessExpire(), TimeUnit.SECONDS);
    }

    @Override
    public SecurityUser getCachedUserInfo(Long userId) {
        String key = USER_INFO_KEY_PREFIX + userId;
        Object obj = redisTemplate.opsForValue().get(key);
        if (obj instanceof SecurityUser) {
            SecurityUser user = (SecurityUser) obj;
            // authorities 带 @JsonIgnore 未持久化，反序列化后需从 roles/permissions 重建
            user.rebuildAuthorities();
            return user;
        }
        return null;
    }

    // ==================== 私有方法 ====================

    /**
     * 生成 JWT Token
     */
    private String generateToken(SecurityUser user, String tokenType, long expireSeconds,
                                 String clientId, Collection<String> scopes) {
        Date now = new Date();
        Date expiration = new Date(now.getTime() + expireSeconds * 1000);

        JwtBuilder builder = Jwts.builder()
                .setId(UUID.randomUUID().toString().replace("-", ""))
                .setSubject(String.valueOf(user.getUserId()))
                .claim("userId", user.getUserId())
                .claim("username", user.getUsername())
                .claim("nickname", user.getNickname())
                .claim("roles", user.getRoles())
                .claim("permissions", user.getPermissions())
                .claim("tokenType", tokenType)
                .setIssuedAt(now)
                .setExpiration(expiration);
        // OAuth2 授权码模式：附加 client_id 与 scope claim
        if (StringUtils.hasText(clientId)) {
            builder.claim("client_id", clientId);
        }
        if (scopes != null && !scopes.isEmpty()) {
            builder.claim("scope", String.join(" ", scopes));
        }
        applyIssuerAndAudience(builder, clientId);
        return builder.signWith(rsaKeyProvider.getPrivateKey(), Jwts.SIG.RS256).compact();
    }

    /**
     * 附加 iss 与 aud claim：iss 取 jwt.issuer；aud 为客户端标识（无客户端标识的第一方令牌不设 aud）
     */
    private void applyIssuerAndAudience(JwtBuilder builder, String clientId) {
        if (StringUtils.hasText(jwtProperties.getIssuer())) {
            builder.issuer(jwtProperties.getIssuer());
        }
        if (StringUtils.hasText(clientId)) {
            builder.audience().add(clientId).and();
        }
    }

    /**
     * 签发 OIDC ID Token（OIDC Core 授权码流程）：同一 RSA 私钥 RS256 签名，header 带 kid，
     * 有效期与 Access Token 一致；sub 为用户 ID 字符串，aud 为客户端标识，nonce 原样带回（可空）
     */
    @Override
    public String generateIdToken(SecurityUser user, String clientId, String nonce, Collection<String> scopes) {
        Date now = new Date();
        Date expiration = new Date(now.getTime() + jwtProperties.getAccessExpire() * 1000);
        JwtBuilder builder = Jwts.builder()
                .header().keyId(rsaKeyProvider.getKeyId()).and()
                .setId(UUID.randomUUID().toString().replace("-", ""))
                .issuer(jwtProperties.getIssuer())
                .subject(String.valueOf(user.getUserId()))
                .audience().add(clientId).and()
                .claim("azp", clientId)
                .claim("preferred_username", user.getUsername())
                .claim("name", StringUtils.hasText(user.getNickname()) ? user.getNickname() : user.getUsername())
                .claim("nonce", nonce)
                .claim("tokenType", TOKEN_TYPE_ID)
                .issuedAt(now)
                .expiration(expiration);
        if (scopes != null && !scopes.isEmpty()) {
            builder.claim("scope", String.join(" ", scopes));
        }
        return builder.signWith(rsaKeyProvider.getPrivateKey(), Jwts.SIG.RS256).compact();
    }

    /**
     * 从 Claims 构建 SecurityUser
     */
    @SuppressWarnings("unchecked")
    private SecurityUser buildSecurityUserFromClaims(Claims claims) {
        SecurityUser user = new SecurityUser();
        user.setUserId(claims.get("userId", Long.class));
        user.setUsername(claims.get("username", String.class));
        user.setNickname(claims.get("nickname", String.class));

        Object rolesObj = claims.get("roles");
        if (rolesObj instanceof Collection) {
            user.setRoles(new HashSet<>((Collection<String>) rolesObj));
        } else {
            user.setRoles(new HashSet<>());
        }

        Object permsObj = claims.get("permissions");
        if (permsObj instanceof Collection) {
            user.setPermissions(new HashSet<>((Collection<String>) permsObj));
        } else {
            user.setPermissions(new HashSet<>());
        }

        // 根据 roles/permissions 构建 authorities
        user.rebuildAuthorities();
        user.setStatus(1);
        return user;
    }

    /**
     * 获取 Token 的 JTI（唯一 ID）
     */
    private String getTokenId(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(rsaKeyProvider.getPublicKey())
                    .build()
                    .parseSignedClaims(removePrefix(token))
                    .getPayload();
            return claims.getId();
        } catch (JwtException e) {
            return "";
        }
    }

    /**
     * 获取 Token 剩余有效期（秒）
     */
    private Long getRemainingExpiration(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(rsaKeyProvider.getPublicKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            long remaining = (claims.getExpiration().getTime() - System.currentTimeMillis()) / 1000;
            return remaining > 0 ? remaining : 0L;
        } catch (JwtException e) {
            return null;
        }
    }

    /**
     * 将 Token 加入黑名单
     */
    private void blacklistToken(String token, long ttlSeconds) {
        redisTemplate.opsForValue().set(blacklistKey(token), "1", ttlSeconds, TimeUnit.SECONDS);
    }

    /**
     * 黑名单键：令牌的 SHA-256 十六进制摘要
     * （不使用 String.hashCode()：仅 32 位且算法固定，不同令牌可能碰撞导致正常令牌被误判为已失效）
     */
    private String blacklistKey(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            }
            return BLACKLIST_KEY_PREFIX + hex;
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 必然支持，不会发生
            throw new IllegalStateException(e);
        }
    }

    /**
     * 从 Redis 中删除 Token
     */
    private void removeFromRedis(String token, String tokenType) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(rsaKeyProvider.getPublicKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            Long userId = claims.get("userId", Long.class);
            String jti = claims.getId();
            String key = (TOKEN_TYPE_ACCESS.equals(tokenType) ? ACCESS_KEY_PREFIX : REFRESH_KEY_PREFIX) + userId + ":" + jti;
            redisTemplate.delete(key);
        } catch (JwtException e) {
            log.warn("从 Redis 删除 Token 失败: {}", e.getMessage());
        }
    }

    /**
     * 去除 Bearer 前缀
     */
    private String removePrefix(String token) {
        if (token != null && token.startsWith(jwtProperties.getTokenPrefix())) {
            return token.substring(jwtProperties.getTokenPrefix().length());
        }
        return token;
    }
}
