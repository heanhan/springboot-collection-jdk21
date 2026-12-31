package com.example.agentscope.harness.controller;

import com.alibaba.fastjson2.JSON;
import com.example.agentscope.harness.model.LabChatRequest;
import com.example.agentscope.harness.model.LabChatResponse;
import com.example.agentscope.harness.model.LabRouteDecision;
import com.example.agentscope.harness.service.LabCoreAgentService;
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
 * 知识点 1/2：智能体与消息事件
 *
 * <p>/chat 与 /react-chat 对照 HarnessAgent 与裸 ReActAgent；
 * /structured 演示结构化输出；/stream 用 SSE 把执行过程的细粒度事件逐条推送，
 * 可以直观看到「推理 → 工具调用 → 工具结果 → 继续推理 → 最终回答」的全过程。</p>
 */
@RestController
@RequestMapping("/harness/agent")
public class AgentBasicController {

    private static final Logger log = LoggerFactory.getLogger(AgentBasicController.class);

    @Resource
    private LabCoreAgentService labCoreAgentService;

    /**
     * HarnessAgent 同步对话
     */
    @PostMapping("/chat")
    public LabChatResponse chat(@Valid @RequestBody LabChatRequest request) {
        return labCoreAgentService.chat(request);
    }

    /**
     * 裸 ReActAgent 同步对话（对照组）
     */
    @PostMapping("/react-chat")
    public LabChatResponse reactChat(@Valid @RequestBody LabChatRequest request) {
        return labCoreAgentService.reactChat(request);
    }

    /**
     * 结构化输出：把用户问题分类为 WEATHER / BUDGET / ITINERARY / OTHER
     */
    @PostMapping("/structured")
    public LabRouteDecision structured(@Valid @RequestBody LabChatRequest request) {
        return labCoreAgentService.classifyIntent(request);
    }

    /**
     * SSE 事件流：每个 AgentEvent 转成一条 data: JSON。
     * 事件类型包括 AGENT_START、MODEL_CALL_START、TEXT_BLOCK_DELTA、
     * TOOL_CALL_START、TOOL_RESULT_END、AGENT_RESULT、AGENT_END 等。
     */
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@Valid @RequestBody LabChatRequest request) {
        // 0L 表示不超时，由模型调用超时与客户端断开控制生命周期
        SseEmitter emitter = new SseEmitter(0L);
        labCoreAgentService.streamEvents(request).subscribe(
                event -> sendEvent(emitter, event),
                error -> {
                    log.error("事件流执行失败：{}", error.getMessage());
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
     * 把不同类型的 AgentEvent 翻译成可读 JSON。
     * 这里刻意只挑选最有教学价值的字段，完整事件结构可打断点观察。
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
            // 客户端断开属于正常情况，终止推送即可
            throw new IllegalStateException("SSE 客户端已断开", exception);
        }
    }
}