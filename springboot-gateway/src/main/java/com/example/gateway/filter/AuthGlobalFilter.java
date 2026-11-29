package com.example.gateway.filter;

import com.example.gateway.config.GatewayAuthProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

/**
 * 网关统一鉴权过滤器（粗粒度）：
 * 白名单放行 → 剥离伪造用户头 → JWK 离线验签（RS256，公钥缓存）→ tokenType=access 校验 → 透传 Authorization 下传。
 * 细粒度 URL/方法权限不在网关做，由授权中心动态鉴权与下游服务承担。
 * gateway.auth.enabled=false 时仅剥离伪造头后直接放行。
 */
@Slf4j
@Component
public class AuthGlobalFilter implements GlobalFilter, Ordered {

    /** 网关下传的用户信息头（仅日志/排查用途，下游不信任，身份以 JWT 为准） */
    public static final String X_USER_ID = "X-User-Id";
    public static final String X_USERNAME = "X-Username";

    private static final String UNAUTHORIZED_BODY = "{\"code\":401,\"message\":\"未认证或令牌已失效\"}";

    private final GatewayAuthProperties properties;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();
    private final ReactiveJwtDecoder jwtDecoder;

    public AuthGlobalFilter(GatewayAuthProperties properties) {
        this.properties = properties;
        // 关闭鉴权时不初始化解码器，避免无 jwk-uri 配置导致启动失败
        this.jwtDecoder = properties.isEnabled()
                ? NimbusReactiveJwtDecoder.withJwkSetUri(properties.getJwkUri())
                        .jwsAlgorithm(SignatureAlgorithm.RS256)
                        .build()
                : null;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();

        // 无条件剥离客户端传入的用户信息头，防止伪造身份（即使鉴权关闭也剥离）
        ServerHttpRequest.Builder builder = request.mutate();
        builder.headers(headers -> {
            headers.remove(X_USER_ID);
            headers.remove(X_USERNAME);
        });

        String path = request.getPath().value();
        if (!properties.isEnabled() || isIgnored(path) || HttpMethod.OPTIONS.equals(request.getMethod())) {
            return chain.filter(exchange.mutate().request(builder.build()).build());
        }

        String authorization = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return unauthorized(exchange);
        }

        String token = authorization.substring(7);
        return jwtDecoder.decode(token)
                .flatMap(jwt -> {
                    if (!"access".equals(jwt.getClaimAsString("tokenType"))) {
                        return unauthorized(exchange);
                    }
                    // 验签通过：透传 Authorization（下游 starter 自行复验），附加信息头
                    ServerHttpRequest forwarded = builder
                            .header(X_USER_ID, jwt.getClaimAsString("userId"))
                            .header(X_USERNAME, jwt.getClaimAsString("username"))
                            .build();
                    return chain.filter(exchange.mutate().request(forwarded).build());
                })
                .onErrorResume(e -> {
                    log.warn("gateway auth rejected, path={}, reason={}", path, e.getMessage());
                    return unauthorized(exchange);
                });
    }

    private boolean isIgnored(String path) {
        for (String pattern : properties.getIgnorePaths()) {
            if (pathMatcher.match(pattern, path)) {
                return true;
            }
        }
        return false;
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        DataBuffer buffer = response.bufferFactory()
                .wrap(UNAUTHORIZED_BODY.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        // 在 RequestIdGlobalFilter（HIGHEST_PRECEDENCE）之后，保证鉴权拒绝响应也携带追踪标识
        return Ordered.HIGHEST_PRECEDENCE + 100;
    }
}