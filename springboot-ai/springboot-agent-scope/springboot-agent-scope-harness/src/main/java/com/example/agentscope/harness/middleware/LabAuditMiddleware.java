package com.example.agentscope.harness.middleware;

import com.example.agentscope.harness.model.MiddlewareTraceEntry;
import io.agentscope.core.agent.Agent;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.middleware.ActingInput;
import io.agentscope.core.middleware.AgentInput;
import io.agentscope.core.middleware.MiddlewareBase;
import io.agentscope.core.middleware.ModelCallInput;
import io.agentscope.core.middleware.ReasoningInput;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.function.Function;

/**
 * 审计中间件：演示 Middleware 的四个拦截点与洋葱模型
 *
 * <p>MiddlewareBase 提供四个默认方法，分别包住一次调用的不同阶段：
 * <br>onAgent —— 整个智能体调用（最外层）；
 * <br>onReasoning —— 每一轮「推理」（组装消息 + 调模型 + 解析流）；
 * <br>onActing —— 每一轮「行动」（执行模型要求的工具调用）；
 * <br>onModelCall —— 最内层的原始模型 API 调用。</p>
 *
 * <p>每个方法都收到 next 函数：调用 next 表示「放行给下一层」，
 * 不调用 next 就能短路整条链。order() 越大越靠外（本类 order=20，
 * 时间提示中间件 order=10，所以审计先执行、时间提示后执行）。</p>
 *
 * <p>本类把每次拦截写入内存环形队列（最多 200 条），
 * 通过 /harness/middleware/trace 接口回看执行顺序与耗时。</p>
 */
@Component
public class LabAuditMiddleware implements MiddlewareBase {

    private static final Logger log = LoggerFactory.getLogger(LabAuditMiddleware.class);
    private static final DateTimeFormatter TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    private static final int MAX_ENTRIES = 200;

    private final ConcurrentLinkedDeque<MiddlewareTraceEntry> entries =
            new ConcurrentLinkedDeque<MiddlewareTraceEntry>();

    /**
     * order 越大越靠近洋葱外层：20 > 10，本中间件先于 LabTimeHintMiddleware 执行
     */
    @Override
    public int order() {
        return 20;
    }

    @Override
    public Flux<AgentEvent> onAgent(
            Agent agent, RuntimeContext ctx, AgentInput input,
            Function<AgentInput, Flux<AgentEvent>> next) {
        long start = System.currentTimeMillis();
        int messageCount = input.msgs() == null ? 0 : input.msgs().size();
        record("onAgent", agent, ctx, "进入智能体调用，输入消息 " + messageCount + " 条", -1);
        return next.apply(input).doFinally(signal -> {
            long cost = System.currentTimeMillis() - start;
            record("onAgent", agent, ctx, "智能体调用结束，信号=" + signal, cost);
            log.info("[审计] agent={} session={} 总耗时={}ms", agent.getName(), sessionId(ctx), cost);
        });
    }

    @Override
    public Flux<AgentEvent> onReasoning(
            Agent agent, RuntimeContext ctx, ReasoningInput input,
            Function<ReasoningInput, Flux<AgentEvent>> next) {
        long start = System.currentTimeMillis();
        int messageCount = input.messages() == null ? 0 : input.messages().size();
        int toolCount = input.tools() == null ? 0 : input.tools().size();
        record("onReasoning", agent, ctx,
                "推理开始，上下文消息 " + messageCount + " 条，可用工具 " + toolCount + " 个", -1);
        return next.apply(input).doFinally(signal ->
                record("onReasoning", agent, ctx, "推理结束", System.currentTimeMillis() - start));
    }

    @Override
    public Flux<AgentEvent> onActing(
            Agent agent, RuntimeContext ctx, ActingInput input,
            Function<ActingInput, Flux<AgentEvent>> next) {
        long start = System.currentTimeMillis();
        List<String> toolNames = new ArrayList<String>();
        if (input.toolCalls() != null) {
            for (ToolUseBlock toolCall : input.toolCalls()) {
                toolNames.add(toolCall.getName());
            }
        }
        record("onActing", agent, ctx, "执行工具调用：" + toolNames, -1);
        return next.apply(input).doFinally(signal ->
                record("onActing", agent, ctx, "工具执行结束：" + toolNames,
                        System.currentTimeMillis() - start));
    }

    @Override
    public Flux<AgentEvent> onModelCall(
            Agent agent, RuntimeContext ctx, ModelCallInput input,
            Function<ModelCallInput, Flux<AgentEvent>> next) {
        long start = System.currentTimeMillis();
        String modelName = input.model() == null ? "unknown" : input.model().getModelName();
        record("onModelCall", agent, ctx, "调用模型 " + modelName, -1);
        return next.apply(input).doFinally(signal ->
                record("onModelCall", agent, ctx, "模型调用结束 " + modelName,
                        System.currentTimeMillis() - start));
    }

    /**
     * 返回最近的拦截记录（新记录在前）
     */
    public List<MiddlewareTraceEntry> recentEntries() {
        List<MiddlewareTraceEntry> result = new ArrayList<MiddlewareTraceEntry>(entries);
        // ConcurrentLinkedDeque 按插入顺序迭代，反转为「最新在前」
        java.util.Collections.reverse(result);
        return result;
    }

    private void record(String phase, Agent agent, RuntimeContext ctx, String detail, long cost) {
        MiddlewareTraceEntry entry = new MiddlewareTraceEntry(
                phase,
                agent == null ? "unknown" : agent.getName(),
                sessionId(ctx),
                detail,
                cost,
                LocalDateTime.now().format(TIME_FORMATTER));
        entries.addLast(entry);
        while (entries.size() > MAX_ENTRIES) {
            entries.pollFirst();
        }
    }

    private String sessionId(RuntimeContext ctx) {
        return ctx == null ? "unknown" : ctx.getSessionId();
    }
}