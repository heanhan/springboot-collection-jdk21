package com.example.gateway.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 网关统一鉴权配置（前缀 gateway.auth，全部字面量）。
 * enabled=false 时网关退化为纯路由（鉴权交给下游服务 starter）。
 */
@Data
@Component
@ConfigurationProperties(prefix = "gateway.auth")
public class GatewayAuthProperties {

    /** 是否启用网关验签 */
    private boolean enabled = true;

    /** 授权中心 JWK 公钥端点 */
    private String jwkUri;

    /** 白名单路径（Ant 风格）：公开端点与 SSO 浏览器会话链路（无 JWT） */
    private List<String> ignorePaths = new ArrayList<>();
}