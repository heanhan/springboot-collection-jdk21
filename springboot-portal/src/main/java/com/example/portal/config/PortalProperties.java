package com.example.portal.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "portal")
public record PortalProperties(
        String oauthBaseUrl,
        String jwkUri,
        String gatewayUrl,
        String refreshCookieName,
        String refreshCookiePath,
        boolean refreshCookieSecure,
        long ssoTicketSeconds
) {
}
