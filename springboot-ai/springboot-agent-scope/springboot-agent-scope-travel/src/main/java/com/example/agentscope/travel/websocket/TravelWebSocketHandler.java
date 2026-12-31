package com.example.agentscope.travel.websocket;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.example.agentscope.travel.api.TravelChatRequest;
import com.example.agentscope.travel.service.TravelGuideService;
import com.example.agentscope.travel.stream.TravelStreamEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import reactor.core.Disposable;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket 流式问答处理器（全双工）。
 *
 * <p>与 SSE / NDJSON 的核心区别：
 * <br>1. 双向通信——客户端可随时发 stop 打断正在生成的回答；
 * <br>2. 心跳——客户端发 ping，服务端回 pong，用于检测连接存活；
 * <br>3. 连接复用——一条 WS 连接可承载多轮问答，无需每次建连。</p>
 *
 * <p>客户端消息格式（JSON）：
 * <br>{"action":"chat","sessionId":"xxx","message":"..."} —— 发起问答
 * <br>{"action":"stop"} —— 打断当前生成
 * <br>{"action":"ping"} —— 心跳探测</p>
 *
 * <p>服务端推送格式与 SSE / NDJSON 一致：{"type":"...","data":{...}}，
 * 额外增加 connected / pong / stopped 三种连接管理事件。</p>
 */
@Component
public class TravelWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(TravelWebSocketHandler.class);

    private final TravelGuideService travelGuideService;

    /** 每个 WS 会话当前正在执行的流订阅，stop 时 dispose 取消。 */
    private final Map<String, Disposable> activeStreams = new ConcurrentHashMap<String, Disposable>();

    public TravelWebSocketHandler(TravelGuideService travelGuideService) {
        this.travelGuideService = travelGuideService;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        log.info("WebSocket 连接建立：id={}", session.getId());
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("wsSessionId", session.getId());
        sendEvent(session, "connected", data);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        String payload = message.getPayload();
        JSONObject json;
        try {
            json = JSON.parseObject(payload);
        } catch (Exception exception) {
            sendEvent(session, "error", errorData("消息格式错误，需要 JSON"));
            return;
        }

        String action = json.getString("action");
        if (action == null) {
            sendEvent(session, "error", errorData("缺少 action 字段"));
            return;
        }

        switch (action) {
            case "chat":
                handleChat(session, json);
                break;
            case "stop":
                handleStop(session);
                break;
            case "ping":
                sendEvent(session, "pong", new LinkedHashMap<String, Object>());
                break;
            default:
                sendEvent(session, "error", errorData("未知 action: " + action));
        }
    }

    private void handleChat(WebSocketSession session, JSONObject json) {
        String sessionId = json.getString("sessionId");
        String userMessage = json.getString("message");
        if (sessionId == null || sessionId.isBlank() || userMessage == null || userMessage.isBlank()) {
            sendEvent(session, "error", errorData("chat 需要 sessionId 和 message"));
            return;
        }

        // 同一连接同时只允许一个流，先停掉旧的
        handleStop(session);

        TravelChatRequest request = new TravelChatRequest();
        request.setSessionId(sessionId);
        request.setMessage(userMessage);

        log.info("WebSocket chat：wsId={}, sessionId={}", session.getId(), sessionId);

        Disposable subscription = travelGuideService.chatStream(request)
                .subscribe(
                        event -> sendEvent(session, event.getType(), event.getData()),
                        error -> {
                            log.error("WebSocket 流式问答失败：wsId={}, error={}",
                                    session.getId(), error.getMessage());
                            sendEvent(session, "error", errorData(
                                    error.getMessage() == null ? "服务内部错误" : error.getMessage()));
                            activeStreams.remove(session.getId());
                        },
                        () -> {
                            sendEvent(session, "close", new LinkedHashMap<String, Object>());
                            activeStreams.remove(session.getId());
                        });

        activeStreams.put(session.getId(), subscription);
    }

    private void handleStop(WebSocketSession session) {
        Disposable existing = activeStreams.remove(session.getId());
        if (existing != null && !existing.isDisposed()) {
            existing.dispose();
            log.info("WebSocket 打断生成：wsId={}", session.getId());
            sendEvent(session, "stopped", new LinkedHashMap<String, Object>());
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        log.info("WebSocket 连接关闭：id={}, status={}", session.getId(), status);
        Disposable existing = activeStreams.remove(session.getId());
        if (existing != null && !existing.isDisposed()) {
            existing.dispose();
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.warn("WebSocket 传输错误：id={}, error={}", session.getId(), exception.getMessage());
        Disposable existing = activeStreams.remove(session.getId());
        if (existing != null && !existing.isDisposed()) {
            existing.dispose();
        }
    }

    private void sendEvent(WebSocketSession session, String type, Map<String, Object> data) {
        if (!session.isOpen()) {
            return;
        }
        try {
            Map<String, Object> envelope = new LinkedHashMap<String, Object>();
            envelope.put("type", type);
            envelope.put("data", data);
            session.sendMessage(new TextMessage(JSON.toJSONString(envelope)));
        } catch (IOException exception) {
            log.debug("WebSocket 发送失败（客户端可能已断开）：{}", exception.getMessage());
        }
    }

    private Map<String, Object> errorData(String message) {
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("message", message);
        return data;
    }
}