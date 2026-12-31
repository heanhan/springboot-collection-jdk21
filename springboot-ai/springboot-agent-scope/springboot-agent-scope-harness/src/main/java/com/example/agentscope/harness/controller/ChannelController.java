package com.example.agentscope.harness.controller;

import com.alibaba.fastjson2.JSON;
import com.example.agentscope.harness.model.LabChatRequest;
import com.example.agentscope.harness.model.LabChatResponse;
import com.example.agentscope.harness.service.LabChannelService;
import io.agentscope.core.event.AgentEndEvent;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.event.AgentResultEvent;
import io.agentscope.core.event.AgentStartEvent;
import io.agentscope.core.event.RequireUserConfirmEvent;
import io.agentscope.core.event.TextBlockDeltaEvent;
import io.agentscope.core.event.ToolCallStartEvent;
import io.agentscope.core.event.ToolResultEndEvent;
import io.agentscope.core.message.ToolUseBlock;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 知识点 17：Channel / Gateway（网关 + ChatUi 通道）
 *
 * <p>体验顺序：
 * <br>1）GET /info 看网关路由配置：主 Agent 是 lab-harness，通道 chatui，DmScope.MAIN；
 * <br>2）POST /chat 用同一 (userId, sessionId) 经通道对话，回复来自 lab-harness
 * （与 /harness/harness/chat 直连同一个 Agent，可对照上下文是否共享）；
 * <br>3）POST /stream 用 SSE 观察通道事件流（与直连 streamEvents 同样的细粒度事件）；
 * <br>4）GET /outbound 取出网关缓冲的主动出站消息（同步对话通常为空，队列承载主动投递）。</p>
 */
@RestController
@RequestMapping("/harness/channel")
public class ChannelController {

    private static final Logger log = LoggerFactory.getLogger(ChannelController.class);

    @Resource
    private LabChannelService labChannelService;

    /**
     * 网关与通道路由配置总览
     */
    @GetMapping("/info")
    public Map<String, Object> info() {
        return labChannelService.info();
    }

    /**
     * 通道同步对话（经网关路由到主 Agent）
     */
    @PostMapping("/chat")
    public LabChatResponse chat(@Valid @RequestBody LabChatRequest request) {
        return labChannelService.chat(request);
    }

    /**
     * 通道 SSE 事件流：每个 AgentEvent 转成一条 data: JSON
     */
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@Valid @RequestBody LabChatRequest request) {
        SseEmitter emitter = new SseEmitter(0L);
        labChannelService.streamEvents(request).subscribe(
                event -> sendEvent(emitter, event),
                error -> {
                    log.error("通道事件流执行失败：{}", error.getMessage());
                    emitter.completeWithError(error);
                },
                () -> {
                    try {
                        emitter.send(SseEmitter.event().name("done").data("{}"));
                    } catch (IOException exception) {
                        log.debug("发送结束事件失败（客户端可能已断开）：{}", exception.getMessage());
                    }
                    emitter.complete();
                });
        return emitter;
    }

    /**
     * 取出网关缓冲的主动出站消息（会清空队列）
     */
    @GetMapping("/outbound")
    public Map<String, Object> outbound() {
        return labChannelService.pollOutbound();
    }

    /**
     * 把不同类型的 AgentEvent 翻译成可读 JSON（与 AgentBasicController 同一套教学字段）
     */
    private void sendEvent(SseEmitter emitter, AgentEvent event) {
        Map<String, Object> payload = new LinkedHashMap<String, Object>();
        payload.put("type", event.getType().name());
        if (event instanceof AgentStartEvent start) {
            payload.put("agentName", start.getName());
            payload.put("sessionId", start.getSessionId());
        } else if (event instanceof TextBlockDeltaEvent delta) {
            payload.put("delta", delta.getDelta());
        } else if (event instanceof ToolCallStartEvent toolCall) {
            payload.put("toolCallId", toolCall.getToolCallId());
            payload.put("toolName", toolCall.getToolCallName());
        } else if (event instanceof ToolResultEndEvent toolResult) {
            payload.put("toolName", toolResult.getToolCallName());
            payload.put("state", String.valueOf(toolResult.getState()));
        } else if (event instanceof AgentResultEvent result) {
            payload.put("text", result.getResult() == null ? "" : result.getResult().getTextContent());
        } else if (event instanceof RequireUserConfirmEvent confirm) {
            List<String> toolNames = new ArrayList<String>();
            for (ToolUseBlock toolCall : confirm.getToolCalls()) {
                toolNames.add(toolCall.getName());
            }
            payload.put("pendingTools", toolNames);
        } else if (event instanceof AgentEndEvent) {
            payload.put("finished", true);
        }
        try {
            emitter.send(SseEmitter.event().data(JSON.toJSONString(payload)));
        } catch (IOException exception) {
            throw new IllegalStateException("SSE 客户端已断开", exception);
        }
    }
}