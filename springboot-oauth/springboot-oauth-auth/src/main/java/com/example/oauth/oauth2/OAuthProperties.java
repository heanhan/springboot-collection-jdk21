package com.example.oauth.oauth2;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * OAuth2 配置属性
 * <p>
 * 对应 application.yml 中的 oauth.* 配置项
 */
@Data
@Component
@ConfigurationProperties(prefix = "oauth")
public class OAuthProperties {

    /** 授权码有效期（秒），默认 60 秒 */
    private Long codeExpire = 60L;
}