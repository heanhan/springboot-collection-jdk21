package com.example.agentscope.harness.service;

import com.example.agentscope.harness.config.HarnessLabProperties;
import com.example.agentscope.harness.model.LabChatRequest;
import com.example.agentscope.harness.model.PendingToolCall;
import com.example.agentscope.harness.model.PermissionChatResponse;
import com.example.agentscope.harness.model.PermissionConfirmRequest;
import com.example.agentscope.harness.model.PermissionModeRequest;
import com.example.agentscope.harness.model.PermissionRulesVo;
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
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionMode;
import io.agentscope.core.permission.PermissionRule;
import io.agentscope.core.state.AgentState;
import io.agentscope.harness.agent.HarnessAgent;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 知识点 Permission System：权限规则、模式切换与 HITL（人工确认）流程
 *
 * <p>HITL完整链路：
 * <br>1）chat 时模型发起 write_file / execute 调用，权限引擎命中 ASK 规则；
 * <br>2）Agent 暂停，事件流里出现 RequireUserConfirmEvent（携带 replyId 与待确认 ToolUseBlock），
 * 本轮 streamEvents 正常结束，本服务把待确认调用暂存在内存表里；
 * <br>3）confirm 接口构造一条特殊 UserMessage：metadata 里放
 * Msg.METADATA_CONFIRM_RESULTS = List&lt;ConfirmResult&gt;（同意/拒绝 + 原 ToolUseBlock），
 * 再发给同一个 Agent，框架校验 id 匹配后继续推理；
 * <br>4）拒绝时框架把「被拒绝」写回上下文，模型会向用户解释而不是重试。</p>
 *
 * <p>暂停状态本身也持久化在 AgentState 里（ASKING 状态的 ToolUseBlock），
 * 本服务的内存表只是为了让 HTTP 调用方方便地拿到 toolCallId。</p>
 */
@Service
public class LabPermissionService {

    private final HarnessAgent labPermissionAgent;
    private final Duration timeout;

    /**
     * 待确认调用暂存表：key = userId|sessionId。
     * 生产环境应把这份信息放进业务存储，这里学习演示用内存表即可。
     */
    private final Map<String, PendingConfirmation> pendingBySession = new ConcurrentHashMap<String, PendingConfirmation>();

    public LabPermissionService(HarnessAgent labPermissionAgent, HarnessLabProperties properties) {
        this.labPermissionAgent = labPermissionAgent;
        this.timeout = Duration.ofSeconds(properties.getTimeoutSeconds());
    }

    /**
     * 权限演示对话：可能正常完成，也可能暂停等待人工确认
     */
    public PermissionChatResponse chat(LabChatRequest request) {
        RuntimeContext ctx = buildContext(request.getUserId(), request.getSessionId());
        // 会话里还有未确认的 ASKING 调用时，框架不允许直接发新消息，
        // 这里提前检查并给出友好提示（框架原生报错是英文长文）
        List<ToolUseBlock> asking = askingToolCalls(ctx);
        if (!asking.isEmpty()) {
            throw new IllegalStateException("会话还有等待确认的工具调用：" + describeToolCalls(asking)
                    + "，请先调用 /harness/permission/confirm 批准或拒绝，或换一个新 sessionId");
        }
        long start = System.currentTimeMillis();
        return runAndCollect(List.of(new UserMessage(request.getMessage())), ctx, start);
    }

    /**
     * HITL 确认：对暂停中的某个工具调用给出同意 / 拒绝，然后恢复执行
     */
    public PermissionChatResponse confirm(PermissionConfirmRequest request) {
        RuntimeContext ctx = buildContext(request.getUserId(), request.getSessionId());
        String key = sessionKey(ctx);
        // 内存表优先；应用重启后内存表丢失，从持久化的 AgentState 恢复 ASKING 调用
        PendingConfirmation pending = pendingBySession.get(key);
        if (pending == null) {
            List<ToolUseBlock> asking = askingToolCalls(ctx);
            if (!asking.isEmpty()) {
                AgentState state = labPermissionAgent.getDelegate()
                        .getAgentState(ctx.getUserId(), ctx.getSessionId());
                pending = new PendingConfirmation(state.getReplyId(), asking);
                pendingBySession.put(key, pending);
            }
        }
        if (pending == null) {
            throw new IllegalStateException("当前会话没有待确认的工具调用，请先调用 /harness/permission/chat 触发 ASK 规则");
        }
        ToolUseBlock target = null;
        for (ToolUseBlock toolCall : pending.toolCalls) {
            if (toolCall.getId().equals(request.getToolCallId())) {
                target = toolCall;
                break;
            }
        }
        if (target == null) {
            throw new IllegalArgumentException("toolCallId 不在待确认列表中，请从 /harness/permission/pending 获取正确的 id");
        }

        // 恢复消息的关键在 metadata：ConfirmResult 必须携带暂停时的原 ToolUseBlock，
        // 框架按 id 匹配 ASKING 状态的调用；replyId 用于关联是哪一次暂停请求。
        ConfirmResult confirmResult = new ConfirmResult(request.isApproved(), target);
        Map<String, Object> metadata = new HashMap<String, Object>();
        metadata.put(Msg.METADATA_CONFIRM_RESULTS, List.of(confirmResult));
        metadata.put(Msg.METADATA_CONFIRM_REQUEST_REPLY_ID, pending.replyId);
        String text = request.isApproved() ? "同意执行该工具调用" : "拒绝执行该工具调用";
        Msg resumeMessage = Msg.builder()
                .role(MsgRole.USER)
                .name("user")
                .content(TextBlock.builder().text(text).build())
                .metadata(metadata)
                .build();

        // 先移除旧暂存：恢复后若还有其他 ASKING 调用，新事件会重建暂存表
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
     * 查询会话当前权限模式
     */
    public String getMode(String userId, String sessionId) {
        return labPermissionAgent.getPermissionMode(normalizeUser(userId), sessionId).name();
    }

    /**
     * 切换会话权限模式（保留已配置的规则，只改模式）
     */
    public String setMode(PermissionModeRequest request) {
        PermissionMode mode;
        try {
            mode = PermissionMode.valueOf(request.getMode().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("未知权限模式：" + request.getMode()
                    + "，可选值 DEFAULT / ACCEPT_EDITS / EXPLORE / BYPASS / DONT_ASK");
        }
        labPermissionAgent.setPermissionMode(normalizeUser(request.getUserId()), request.getSessionId(), mode);
        return mode.name();
    }

    /**
     * 查看会话生效的全部权限规则（来自 AgentState 的权限上下文）
     */
    public PermissionRulesVo rules(String userId, String sessionId) {
        AgentState state = labPermissionAgent.getDelegate().getAgentState(normalizeUser(userId), sessionId);
        PermissionContextState context = state.getPermissionContext();
        if (context == null) {
            return new PermissionRulesVo(PermissionMode.DEFAULT.name(), List.of());
        }
        List<PermissionRulesVo.RuleView> views = new ArrayList<PermissionRulesVo.RuleView>();
        appendRules(views, context.getAllowRules());
        appendRules(views, context.getAskRules());
        appendRules(views, context.getDenyRules());
        return new PermissionRulesVo(context.getMode().name(), views);
    }

    /**
     * 执行一轮并收集事件：判断是正常完成还是暂停等待确认。
     * streamEvents 在暂停时也会正常 complete（框架发出 RequestStopEvent 停止本轮），
     * 所以 collectList().block() 对两种结局都适用。
     */
    private PermissionChatResponse runAndCollect(List<Msg> msgs, RuntimeContext ctx, long start) {
        List<AgentEvent> events = labPermissionAgent.streamEvents(msgs, ctx).collectList().block(timeout);
        if (events == null) {
            throw new IllegalStateException("权限演示 Agent 未返回任何事件");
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
                    labPermissionAgent.getName(), ctx.getSessionId(), "WAITING_CONFIRM",
                    "", toPendingViews(confirmEvent.getToolCalls()), elapsed);
        }
        return new PermissionChatResponse(
                labPermissionAgent.getName(), ctx.getSessionId(), "COMPLETED",
                answer == null ? "" : answer, List.of(), elapsed);
    }

    private List<PendingToolCall> toPendingViews(List<ToolUseBlock> toolCalls) {
        List<PendingToolCall> views = new ArrayList<PendingToolCall>();
        for (ToolUseBlock toolCall : toolCalls) {
            views.add(new PendingToolCall(toolCall.getId(), toolCall.getName(), toolCall.getInput()));
        }
        return views;
    }

    private void appendRules(List<PermissionRulesVo.RuleView> views, Map<String, List<PermissionRule>> table) {
        for (List<PermissionRule> rules : table.values()) {
            for (PermissionRule rule : rules) {
                views.add(new PermissionRulesVo.RuleView(
                        rule.toolName(), rule.ruleContent(), rule.behavior().name(), rule.source()));
            }
        }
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
     * 从 AgentState 上下文里找出 ASKING 状态的工具调用。
     * 与框架内部判定一致：最后一条助手消息里 state=ASKING 的 ToolUseBlock。
     * 暂停状态持久化在状态文件里，所以重启后依然能找回来。
     */
    private List<ToolUseBlock> askingToolCalls(RuntimeContext ctx) {
        AgentState state = labPermissionAgent.getDelegate()
                .getAgentState(ctx.getUserId(), ctx.getSessionId());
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