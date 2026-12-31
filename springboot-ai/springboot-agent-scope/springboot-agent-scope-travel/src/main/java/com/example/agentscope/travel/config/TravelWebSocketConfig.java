package com.example.agentscope.travel.config;

import com.example.agentscope.travel.websocket.TravelWebSocketHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * WebSocket 端点注册。
 *
 * <p>路径 /ws/travel，允许所有来源（开发阶段）；
 * 生产环境应收紧 setAllowedOrigins 为前端域名。</p>
 */
@Configuration
@EnableWebSocket
public class TravelWebSocketConfig implements WebSocketConfigurer {

    private final TravelWebSocketHandler travelWebSocketHandler;

    public TravelWebSocketConfig(TravelWebSocketHandler travelWebSocketHandler) {
        this.travelWebSocketHandler = travelWebSocketHandler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(travelWebSocketHandler, "/ws/travel")
                .setAllowedOrigins("*");
    }
}