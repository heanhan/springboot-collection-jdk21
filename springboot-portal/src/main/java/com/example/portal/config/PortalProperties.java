package com.example.portal.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 门户模块自定义配置，来源为 Nacos 的 portal-service.yml。
 */
@Data
@ConfigurationProperties(prefix = "portal")
public class PortalProperties {

    private String oauthBaseUrl;

    private String jwkUri;

    private String gatewayUrl;

    private String refreshCookieName;

    private String refreshCookiePath;

    private boolean refreshCookieSecure;

    private long ssoTicketSeconds;
}
