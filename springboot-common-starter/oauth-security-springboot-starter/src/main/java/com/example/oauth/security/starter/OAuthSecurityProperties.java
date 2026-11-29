package com.example.oauth.security.starter;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 下游服务统一安全配置（前缀 oauth.security，全部字面量）。
 */
@Data
@ConfigurationProperties(prefix = "oauth.security")
public class OAuthSecurityProperties {

    /** 是否启用统一鉴权自动装配；false 时不装配安全链（服务自行处理或纯公开） */
    private boolean enabled = true;

    /** 授权中心 JWK 公钥端点，如 http://localhost:9000/.well-known/jwks.json */
    private String jwkUri;

    /** 白名单 URL（Ant 风格，无需认证即可访问） */
    private List<String> ignoreUrls = new ArrayList<>();

    /** 是否启用 Redis 登录态二次校验（需与授权中心共享 Redis 且容器存在 StringRedisTemplate） */
    private boolean redisCheckEnabled = true;
}