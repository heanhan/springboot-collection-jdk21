package com.example.agentscope.travel.controller;

import com.alibaba.fastjson2.JSON;
import com.example.agentscope.travel.api.TravelChatRequest;
import com.example.agentscope.travel.service.TravelGuideService;
import com.example.agentscope.travel.stream.TravelStreamEvent;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;

/**
 * SSE 流式问答端点。
 *
 * <p>协议特征：HTTP 200 + Content-Type: text/event-stream，
 * 每条事件以 event: 类型 + data: JSON 分帧推送，客户端用 EventSource 或 fetch+ReadableStream 消费。
 * 事件类型：phase（阶段进度）/ delta（逐字增量）/ sources（知识来源）/ done（完成）/ error（异常）。</p>
 *
 * <p>与同步 /chat 共用同一套编排逻辑，区别仅在于指南阶段逐 token 推送而非等全部完成。</p>
 */
@RestController
@RequestMapping("/api/travel")
public class TravelStreamController {

    private static final Logger log = LoggerFactory.getLogger(TravelStreamController.class);

    private final TravelGuideService travelGuideService;

    public TravelStreamController(TravelGuideService travelGuideService) {
        this.travelGuideService = travelGuideService;
    }

    /**
     * SSE 流式问答：POST 请求体与同步 /chat 一致，响应为 text/event-stream。
     */
    @PostMapping(value = "/chat/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatSse(@Valid @RequestBody TravelChatRequest request) {
        log.info("POST /api/travel/chat/sse: sessionId={}", request.getSessionId());
        SseEmitter emitter = new SseEmitter(0L);

        travelGuideService.chatStream(request).subscribe(
                event -> sendEvent(emitter, event),
                error -> {
                    log.error("SSE 流式问答失败：sessionId={}, error={}",
                            request.getSessionId(), error.getMessage());
                    trySendError(emitter, error.getMessage());
                    emitter.completeWithError(error);
                },
                () -> {
                    try {
                        emitter.send(SseEmitter.event().name("close").data("{}"));
                    } catch (IOException exception) {
                        log.debug("发送关闭事件失败（客户端可能已断开）");
                    }
                    emitter.complete();
                });

        emitter.onTimeout(emitter::complete);
        emitter.onError(throwable ->
                log.debug("SSE 连接异常（客户端断开）：{}", throwable.getMessage()));
        return emitter;
    }

    private void sendEvent(SseEmitter emitter, TravelStreamEvent event) {
        try {
            emitter.send(SseEmitter.event()
                    .name(event.getType())
                    .data(JSON.toJSONString(event.getData())));
        } catch (IOException exception) {
            throw new IllegalStateException("SSE 客户端已断开", exception);
        }
    }

    private void trySendError(SseEmitter emitter, String message) {
        try {
            TravelStreamEvent errorEvent = TravelStreamEvent.error(
                    message == null ? "服务内部错误" : message);
            emitter.send(SseEmitter.event()
                    .name(errorEvent.getType())
                    .data(JSON.toJSONString(errorEvent.getData())));
        } catch (IOException exception) {
            log.debug("发送错误事件失败（客户端可能已断开）");
        }
    }
}