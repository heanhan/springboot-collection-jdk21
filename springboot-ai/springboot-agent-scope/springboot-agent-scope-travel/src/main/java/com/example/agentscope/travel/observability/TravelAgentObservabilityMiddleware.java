package com.example.agentscope.travel.observability;

import com.example.agentscope.travel.context.TravelRequestContext;
import io.agentscope.core.agent.Agent;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.event.AgentResultEvent;
import io.agentscope.core.event.ModelCallEndEvent;
import io.agentscope.core.event.ToolCallEndEvent;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.middleware.ActingInput;
import io.agentscope.core.middleware.AgentInput;
import io.agentscope.core.middleware.MiddlewareBase;
import io.agentscope.core.middleware.ModelCallInput;
import io.agentscope.core.middleware.ReasoningInput;
import io.agentscope.core.model.ChatUsage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

/**
 * 智能体调用观测中间件：按级别输出 Agent 链路、模型调用、工具调用的明细日志。
 * <p>INFO 输出调用起止、耗时和 Token 用量等关键指标；DEBUG 输出消息与工具参数摘要；
 * TRACE 输出完整消息内容，用于深度排查提示词问题。</p>
 */
@Component
public class TravelAgentObservabilityMiddleware implements MiddlewareBase {

    private static final Logger log = LoggerFactory.getLogger(TravelAgentObservabilityMiddleware.class);
    // INFO/DEBUG 摘要的最大长度，避免长提示词刷爆日志。
    private static final int PREVIEW_LENGTH = 200;

    @Override
    public Flux<AgentEvent> onAgent(
            Agent agent,
            RuntimeContext runtimeContext,
            AgentInput input,
            Function<AgentInput, Flux<AgentEvent>> next) {
        String requestId = resolveRequestId(runtimeContext);
        String agentName = agent.getName();
        AtomicLong startNanos = new AtomicLong();

        log.info("[Agent] start: agent={}, requestId={}, sessionId={}, inputMsgs={}",
                agentName, requestId, runtimeContext.getSessionId(),
                input.msgs() == null ? 0 : input.msgs().size());
        if (log.isDebugEnabled() && input.msgs() != null) {
            for (Msg msg : input.msgs()) {
                log.debug("[Agent] input: agent={}, requestId={}, role={}, text={}",
                        agentName, requestId, msg.getRole(), preview(msg.getTextContent()));
            }
        }

        return next.apply(input)
                .doOnSubscribe(subscription -> startNanos.set(System.nanoTime()))
                .doOnNext(event -> {
                    if (event instanceof AgentResultEvent resultEvent
                            && log.isDebugEnabled() && resultEvent.getResult() != null) {
                        log.debug("[Agent] result: agent={}, requestId={}, text={}",
                                agentName, requestId,
                                preview(resultEvent.getResult().getTextContent()));
                    }
                })
                .doFinally(signal -> log.info(
                        "[Agent] end: agent={}, requestId={}, signal={}, elapsedMs={}",
                        agentName, requestId, signal, elapsedMillis(startNanos)));
    }

    @Override
    public Flux<AgentEvent> onReasoning(
            Agent agent,
            RuntimeContext runtimeContext,
            ReasoningInput input,
            Function<ReasoningInput, Flux<AgentEvent>> next) {
        String requestId = resolveRequestId(runtimeContext);
        int messageCount = input.messages() == null ? 0 : input.messages().size();
        int toolCount = input.tools() == null ? 0 : input.tools().size();
        log.debug("[Reasoning] round start: agent={}, requestId={}, messages={}, tools={}",
                agent.getName(), requestId, messageCount, toolCount);
        if (log.isTraceEnabled() && input.messages() != null) {
            dumpMessages("Reasoning", agent.getName(), requestId, input.messages());
        }
        return next.apply(input);
    }

    @Override
    public Flux<AgentEvent> onModelCall(
            Agent agent,
            RuntimeContext runtimeContext,
            ModelCallInput input,
            Function<ModelCallInput, Flux<AgentEvent>> next) {
        String requestId = resolveRequestId(runtimeContext);
        String agentName = agent.getName();
        String modelName = input.model() == null ? "unknown" : input.model().getModelName();
        int messageCount = input.messages() == null ? 0 : input.messages().size();
        int toolCount = input.tools() == null ? 0 : input.tools().size();
        AtomicLong startNanos = new AtomicLong();

        log.info("[Model] call start: agent={}, requestId={}, model={}, messages={}, tools={}",
                agentName, requestId, modelName, messageCount, toolCount);
        if (log.isDebugEnabled() && input.messages() != null && !input.messages().isEmpty()) {
            Msg lastMessage = input.messages().get(input.messages().size() - 1);
            log.debug("[Model] last message: agent={}, requestId={}, role={}, text={}",
                    agentName, requestId, lastMessage.getRole(),
                    preview(lastMessage.getTextContent()));
        }
        if (log.isTraceEnabled() && input.messages() != null) {
            dumpMessages("Model", agentName, requestId, input.messages());
        }

        return next.apply(input)
                .doOnSubscribe(subscription -> startNanos.set(System.nanoTime()))
                .doOnNext(event -> {
                    if (event instanceof ModelCallEndEvent endEvent) {
                        logModelCallEnd(agentName, requestId, modelName, startNanos, endEvent);
                    }
                })
                .doOnError(error -> log.error(
                        "[Model] call failed: agent={}, requestId={}, model={}, elapsedMs={}",
                        agentName, requestId, modelName, elapsedMillis(startNanos), error));
    }

    @Override
    public Flux<AgentEvent> onActing(
            Agent agent,
            RuntimeContext runtimeContext,
            ActingInput input,
            Function<ActingInput, Flux<AgentEvent>> next) {
        String requestId = resolveRequestId(runtimeContext);
        String agentName = agent.getName();
        if (input.toolCalls() != null) {
            for (ToolUseBlock toolCall : input.toolCalls()) {
                log.info("[Tool] call start: agent={}, requestId={}, tool={}, toolCallId={}",
                        agentName, requestId, toolCall.getName(), toolCall.getId());
                log.debug("[Tool] arguments: agent={}, requestId={}, tool={}, input={}",
                        agentName, requestId, toolCall.getName(), toolCall.getInput());
            }
        }
        return next.apply(input)
                .doOnNext(event -> {
                    if (event instanceof ToolCallEndEvent endEvent) {
                        log.info("[Tool] call end: agent={}, requestId={}, tool={}, toolCallId={}",
                                agentName, requestId, endEvent.getToolCallName(),
                                endEvent.getToolCallId());
                    }
                });
    }

    private void logModelCallEnd(
            String agentName,
            String requestId,
            String modelName,
            AtomicLong startNanos,
            ModelCallEndEvent endEvent) {
        ChatUsage usage = endEvent.getUsage();
        if (usage == null) {
            log.info("[Model] call end: agent={}, requestId={}, model={}, elapsedMs={}, usage=n/a",
                    agentName, requestId, modelName, elapsedMillis(startNanos));
            return;
        }
        log.info("[Model] call end: agent={}, requestId={}, model={}, elapsedMs={}, "
                        + "inputTokens={}, outputTokens={}, totalTokens={}, cachedTokens={}",
                agentName, requestId, modelName, elapsedMillis(startNanos),
                usage.getInputTokens(), usage.getOutputTokens(),
                usage.getTotalTokens(), usage.getCachedTokens());
    }

    private void dumpMessages(String stage, String agentName, String requestId, List<Msg> messages) {
        for (int index = 0; index < messages.size(); index++) {
            Msg msg = messages.get(index);
            log.trace("[{}] message[{}]: agent={}, requestId={}, role={}, name={}, text={}",
                    stage, index, agentName, requestId, msg.getRole(), msg.getName(),
                    msg.getTextContent());
        }
    }

    private String resolveRequestId(RuntimeContext runtimeContext) {
        if (runtimeContext == null) {
            return "n/a";
        }
        TravelRequestContext requestContext = runtimeContext.get(TravelRequestContext.class);
        return requestContext == null ? "n/a" : requestContext.getRequestId();
    }

    private long elapsedMillis(AtomicLong startNanos) {
        long start = startNanos.get();
        return start == 0L ? -1L : (System.nanoTime() - start) / 1_000_000L;
    }

    private String preview(String text) {
        if (text == null) {
            return "null";
        }
        String flattened = text.replaceAll("\\s+", " ").trim();
        if (flattened.length() <= PREVIEW_LENGTH) {
            return flattened;
        }
        return flattened.substring(0, PREVIEW_LENGTH) + "…(total " + flattened.length() + " chars)";
    }
}