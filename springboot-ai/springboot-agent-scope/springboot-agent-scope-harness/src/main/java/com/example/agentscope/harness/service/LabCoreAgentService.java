package com.example.agentscope.harness.service;

import com.example.agentscope.harness.config.HarnessLabProperties;
import com.example.agentscope.harness.model.LabChatRequest;
import com.example.agentscope.harness.model.LabChatResponse;
import com.example.agentscope.harness.model.LabRouteDecision;
import io.agentscope.core.ReActAgent;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.UserMessage;
import io.agentscope.harness.agent.HarnessAgent;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * 核心组件演示服务：智能体调用、结构化输出、事件流
 *
 * <p>三个关键 API 形态：
 * <br>1）call(...) 返回 Mono&lt;Msg&gt;，block(timeout) 同步取结果；
 * <br>2）call(msgs, Class, ctx) 结构化输出，结果在 Msg.getStructuredData(Class)；
 * <br>3）stream(msgs, ctx) 返回 Flux&lt;AgentEvent&gt;，逐事件观察执行过程。</p>
 */
@Service
public class LabCoreAgentService {

    private final HarnessAgent labCoreAgent;
    private final ReActAgent labBareAgent;
    private final ReActAgent labIntentAgent;
    private final Duration timeout;

    public LabCoreAgentService(
            HarnessAgent labCoreAgent,
            ReActAgent labBareAgent,
            ReActAgent labIntentAgent,
            HarnessLabProperties properties) {
        this.labCoreAgent = labCoreAgent;
        this.labBareAgent = labBareAgent;
        this.labIntentAgent = labIntentAgent;
        this.timeout = Duration.ofSeconds(properties.getTimeoutSeconds());
    }

    /**
     * HarnessAgent 同步对话
     */
    public LabChatResponse chat(LabChatRequest request) {
        RuntimeContext ctx = buildContext(request);
        long start = System.currentTimeMillis();
        Msg answer = labCoreAgent
                .call(List.of(new UserMessage(request.getMessage())), ctx)
                .block(timeout);
        return new LabChatResponse(
                labCoreAgent.getName(),
                request.getSessionId(),
                answer == null ? "" : answer.getTextContent(),
                System.currentTimeMillis() - start);
    }

    /**
     * 裸 ReActAgent 同步对话（对照组）
     */
    public LabChatResponse reactChat(LabChatRequest request) {
        RuntimeContext ctx = buildContext(request);
        long start = System.currentTimeMillis();
        Msg answer = labBareAgent
                .call(List.of(new UserMessage(request.getMessage())), ctx)
                .block(timeout);
        return new LabChatResponse(
                labBareAgent.getName(),
                request.getSessionId(),
                answer == null ? "" : answer.getTextContent(),
                System.currentTimeMillis() - start);
    }

    /**
     * 结构化输出：意图分类
     */
    public LabRouteDecision classifyIntent(LabChatRequest request) {
        RuntimeContext ctx = buildContext(request);
        Msg answer = labIntentAgent
                .call(List.of(new UserMessage(request.getMessage())), LabRouteDecision.class, ctx)
                .block(timeout);
        if (answer == null) {
            throw new IllegalStateException("意图分类未返回结果");
        }
        LabRouteDecision decision = answer.getStructuredData(LabRouteDecision.class);
        if (decision == null) {
            throw new IllegalStateException("模型未按 Schema 输出结构化结果：" + answer.getTextContent());
        }
        return decision;
    }

    /**
     * 事件流：把 HarnessAgent 执行过程的每个 AgentEvent 推给调用方。
     * 注意：旧版 stream(...) 已弃用，2.0 推荐 streamEvents(...) 细粒度事件流。
     */
    public Flux<AgentEvent> streamEvents(LabChatRequest request) {
        RuntimeContext ctx = buildContext(request);
        return labCoreAgent.streamEvents(List.of(new UserMessage(request.getMessage())), ctx);
    }

    /**
     * 构造一次调用的 RuntimeContext。
     * userId + sessionId 决定 AgentState 的持久化命名空间；
     * put 进去的扩展属性只在本次调用链内有效，不会持久化。
     */
    private RuntimeContext buildContext(LabChatRequest request) {
        String userId = request.getUserId() == null || request.getUserId().trim().isEmpty()
                ? "local-demo-user"
                : request.getUserId().trim();
        return RuntimeContext.builder()
                .userId(userId)
                .sessionId(request.getSessionId())
                .put("request_id", UUID.randomUUID().toString().replace("-", ""))
                .build();
    }
}