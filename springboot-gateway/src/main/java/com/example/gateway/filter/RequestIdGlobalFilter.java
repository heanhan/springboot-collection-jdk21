package com.example.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 生成或透传请求追踪标识，并记录不含敏感头的访问日志。
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdGlobalFilter implements GlobalFilter {

    public static final String X_REQUEST_ID = "X-Request-Id";

    private static final Pattern SAFE_REQUEST_ID = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String requestId = resolveRequestId(exchange.getRequest());
        long startNanos = System.nanoTime();

        // 先写入响应头，确保限流拦截等后续过滤器产生的响应也携带追踪标识。
        exchange.getResponse().getHeaders().set(X_REQUEST_ID, requestId);
        ServerHttpRequest request = exchange.getRequest().mutate()
                .header(X_REQUEST_ID, requestId)
                .build();

        return chain.filter(exchange.mutate().request(request).build())
                .doFinally(signal -> {
                    HttpStatusCode status = exchange.getResponse().getStatusCode();
                    long costMillis = (System.nanoTime() - startNanos) / 1_000_000;
                    // 仅记录安全的追踪信息，不记录请求头、查询参数或请求体。
                    log.info("gateway request completed, requestId={}, status={}, cost={}ms",
                            requestId, status == null ? "-" : status.value(), costMillis);
                });
    }

    private String resolveRequestId(ServerHttpRequest request) {
        String incomingRequestId = request.getHeaders().getFirst(X_REQUEST_ID);
        if (incomingRequestId != null && SAFE_REQUEST_ID.matcher(incomingRequestId).matches()) {
            return incomingRequestId;
        }
        return UUID.randomUUID().toString();
    }
}
