package com.example.agentscope.harness.service;

import com.example.agentscope.harness.model.PendingToolCall;
import com.example.agentscope.harness.model.PermissionChatResponse;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.event.AgentResultEvent;
import io.agentscope.core.event.ConfirmResult;
import io.agentscope.core.event.RequireUserConfirmEvent;
import io.agentscope.core.message.ContentBlock;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolCallState;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.message.UserMessage;
import io.agentscope.core.state.AgentState;
import io.agentscope.harness.agent.HarnessAgent;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 通用 HITL（人工确认）会话助手
 *
 * <p>把「ASK 暂停 → 收集待确认调用 → ConfirmResult 恢复」这套与具体业务无关的机制抽出来，
 * 供任何会触发 ASK 的 Agent 复用（权限系统的 write_file / execute、计划模式的 plan_exit 都走同一套）。</p>
 *
 * <p>完整链路：
 * <br>1）chat 时模型发起某个工具调用，权限判定为 ASK（显式 ask 规则或工具自检，如 plan_exit 恒 ASK）；
 * <br>2）Agent 暂停，事件流出现 RequireUserConfirmEvent（携带 replyId 与待确认 ToolUseBlock），
 * 本轮 streamEvents 正常 complete，助手把待确认调用暂存内存表；
 * <br>3）confirm 构造特殊 UserMessage：metadata 放
 * Msg.METADATA_CONFIRM_RESULTS = List&lt;ConfirmResult&gt;（同意/拒绝 + 原 ToolUseBlock）
 * 与 Msg.METADATA_CONFIRM_REQUEST_REPLY_ID = replyId，发给同一 Agent，框架按 id 匹配后继续；
 * <br>4）拒绝时框架把「被拒绝」写回上下文，模型向用户解释而非重试。</p>
 *
 * <p>暂停状态持久化在 AgentState（ASKING 状态的 ToolUseBlock），内存表只是方便 HTTP 调用方拿 toolCallId；
 * 应用重启后内存表丢失，confirm / pending 会从持久化状态恢复。</p>
 */
public class LabHitlSession {

    private final HarnessAgent agent;
    private final Duration timeout;
    private final Map<String, PendingConfirmation> pendingBySession = new ConcurrentHashMap<String, PendingConfirmation>();

    public LabHitlSession(HarnessAgent agent, Duration timeout) {
        this.agent = agent;
        this.timeout = timeout;
    }

    /**
     * 发起一轮对话：可能正常完成，也可能暂停等待人工确认
     */
    public PermissionChatResponse chat(String userId, String sessionId, String message) {
        RuntimeContext ctx = buildContext(userId, sessionId);
        List<ToolUseBlock> asking = askingToolCalls(ctx);
        if (!asking.isEmpty()) {
            throw new IllegalStateException("会话还有等待确认的工具调用：" + describeToolCalls(asking)
                    + "，请先调用 confirm 接口批准或拒绝，或换一个新 sessionId");
        }
        long start = System.currentTimeMillis();
        return runAndCollect(List.of(new UserMessage(message)), ctx, start);
    }

    /**
     * 对暂停中的某个工具调用给出同意 / 拒绝，然后恢复执行
     */
    public PermissionChatResponse confirm(String userId, String sessionId, String toolCallId, boolean approved) {
        RuntimeContext ctx = buildContext(userId, sessionId);
        String key = sessionKey(ctx);
        PendingConfirmation pending = pendingBySession.get(key);
        if (pending == null) {
            List<ToolUseBlock> asking = askingToolCalls(ctx);
            if (!asking.isEmpty()) {
                AgentState state = agent.getDelegate().getAgentState(ctx.getUserId(), ctx.getSessionId());
                pending = new PendingConfirmation(state.getReplyId(), asking);
                pendingBySession.put(key, pending);
            }
        }
        if (pending == null) {
            throw new IllegalStateException("当前会话没有待确认的工具调用，请先调用 chat 接口触发 ASK");
        }
        ToolUseBlock target = null;
        for (ToolUseBlock toolCall : pending.toolCalls) {
            if (toolCall.getId().equals(toolCallId)) {
                target = toolCall;
                break;
            }
        }
        if (target == null) {
            throw new IllegalArgumentException("toolCallId 不在待确认列表中，请从 pending 接口获取正确的 id");
        }

        ConfirmResult confirmResult = new ConfirmResult(approved, target);
        Map<String, Object> metadata = new HashMap<String, Object>();
        metadata.put(Msg.METADATA_CONFIRM_RESULTS, List.of(confirmResult));
        metadata.put(Msg.METADATA_CONFIRM_REQUEST_REPLY_ID, pending.replyId);
        String text = approved ? "同意执行该工具调用" : "拒绝执行该工具调用";
        Msg resumeMessage = Msg.builder()
                .role(MsgRole.USER)
                .name("user")
                .content(TextBlock.builder().text(text).build())
                .metadata(metadata)
                .build();

        pendingBySession.remove(key);
        long start = System.currentTimeMillis();
        return runAndCollect(List.of(resumeMessage), ctx, start);
    }

    /**
     * 查看当前会话待确认的工具调用（内存表没有时从持久化状态恢复）
     */
    public List<PendingToolCall> pending(String userId, String sessionId) {
        RuntimeContext ctx = buildContext(userId, sessionId);
        PendingConfirmation pending = pendingBySession.get(sessionKey(ctx));
        if (pending != null) {
            return toPendingViews(pending.toolCalls);
        }
        return toPendingViews(askingToolCalls(ctx));
    }

    /**
     * 执行一轮并收集事件：判断正常完成还是暂停等待确认。
     * streamEvents 暂停时也会正常 complete（框架发 RequestStopEvent 停止本轮），
     * 所以 collectList().block() 对两种结局都适用。
     */
    private PermissionChatResponse runAndCollect(List<Msg> msgs, RuntimeContext ctx, long start) {
        List<AgentEvent> events = agent.streamEvents(msgs, ctx).collectList().block(timeout);
        if (events == null) {
            throw new IllegalStateException("Agent 未返回任何事件：" + agent.getName());
        }
        String answer = "";
        RequireUserConfirmEvent confirmEvent = null;
        for (AgentEvent event : events) {
            if (event instanceof AgentResultEvent result && result.getResult() != null) {
                answer = result.getResult().getTextContent();
            } else if (event instanceof RequireUserConfirmEvent confirm) {
                confirmEvent = confirm;
            }
        }
        long elapsed = System.currentTimeMillis() - start;
        if (confirmEvent != null) {
            pendingBySession.put(sessionKey(ctx),
                    new PendingConfirmation(confirmEvent.getReplyId(), confirmEvent.getToolCalls()));
            return new PermissionChatResponse(
                    agent.getName(), ctx.getSessionId(), "WAITING_CONFIRM",
                    "", toPendingViews(confirmEvent.getToolCalls()), elapsed);
        }
        return new PermissionChatResponse(
                agent.getName(), ctx.getSessionId(), "COMPLETED",
                answer == null ? "" : answer, List.of(), elapsed);
    }

    private List<PendingToolCall> toPendingViews(List<ToolUseBlock> toolCalls) {
        List<PendingToolCall> views = new ArrayList<PendingToolCall>();
        for (ToolUseBlock toolCall : toolCalls) {
            views.add(new PendingToolCall(toolCall.getId(), toolCall.getName(), toolCall.getInput()));
        }
        return views;
    }

    private RuntimeContext buildContext(String userId, String sessionId) {
        return RuntimeContext.builder()
                .userId(normalizeUser(userId))
                .sessionId(sessionId)
                .build();
    }

    private String normalizeUser(String userId) {
        return userId == null || userId.trim().isEmpty() ? "local-demo-user" : userId.trim();
    }

    private String sessionKey(RuntimeContext ctx) {
        return ctx.getUserId() + "|" + ctx.getSessionId();
    }

    /**
     * 从 AgentState 上下文找出 ASKING 状态的工具调用：
     * 最后一条助手消息里 state=ASKING 的 ToolUseBlock（与框架内部判定一致）。
     */
    private List<ToolUseBlock> askingToolCalls(RuntimeContext ctx) {
        AgentState state = agent.getDelegate().getAgentState(ctx.getUserId(), ctx.getSessionId());
        List<Msg> context = state.getContext();
        Msg lastAssistant = null;
        for (int i = context.size() - 1; i >= 0; i--) {
            if (context.get(i).getRole() == MsgRole.ASSISTANT) {
                lastAssistant = context.get(i);
                break;
            }
        }
        if (lastAssistant == null) {
            return List.of();
        }
        List<ToolUseBlock> asking = new ArrayList<ToolUseBlock>();
        for (ContentBlock block : lastAssistant.getContent()) {
            if (block instanceof ToolUseBlock toolUse && toolUse.getState() == ToolCallState.ASKING) {
                asking.add(toolUse);
            }
        }
        return asking;
    }

    private String describeToolCalls(List<ToolUseBlock> toolCalls) {
        StringBuilder text = new StringBuilder();
        for (ToolUseBlock toolCall : toolCalls) {
            if (text.length() > 0) {
                text.append("、");
            }
            text.append(toolCall.getName()).append("(id=").append(toolCall.getId()).append(")");
        }
        return text.toString();
    }

    /**
     * 一次暂停的现场：replyId + 待确认调用（原 ToolUseBlock 必须原样保留用于恢复）
     */
    private static class PendingConfirmation {

        private final String replyId;

        private final List<ToolUseBlock> toolCalls;

        private PendingConfirmation(String replyId, List<ToolUseBlock> toolCalls) {
            this.replyId = replyId;
            this.toolCalls = toolCalls;
        }
    }
}