package com.example.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

/**
 * 网关基础配置。
 */
@Configuration(proxyBeanMethods = false)
public class GatewayConfig {

    /**
     * 按真实远程地址限流，不读取可伪造的 X-Forwarded-For。
     */
    @Bean
    public IpKeyResolver ipKeyResolver() {
        return new IpKeyResolver();
    }

    /**
     * 引入 oauth2-resource-server 后 Spring Security 响应式默认会拦截全部请求，
     * 此处显式放行：鉴权由 AuthGlobalFilter 统一承担（可配置开关）。
     */
    @Bean
    public SecurityWebFilterChain gatewaySecurityWebFilterChain(ServerHttpSecurity http) {
        http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .authorizeExchange(exchange -> exchange.anyExchange().permitAll());
        return http.build();
    }
}
