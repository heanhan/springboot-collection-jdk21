package com.example.agentscope.harness.service;

import com.example.agentscope.harness.config.HarnessLabConfiguration;
import com.example.agentscope.harness.config.HarnessLabProperties;
import com.example.agentscope.harness.model.CompactionStatusVo;
import com.example.agentscope.harness.model.LabChatRequest;
import com.example.agentscope.harness.model.LabChatResponse;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.UserMessage;
import io.agentscope.core.middleware.MiddlewareBase;
import io.agentscope.core.model.Model;
import io.agentscope.core.state.AgentState;
import io.agentscope.harness.agent.HarnessAgent;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * 知识点 8/9：Harness 架构总览与上下文压缩观察
 *
 * <p>architecture 把 lab-harness 的内部结构「摊开」：内核、中间件链、工具面、
 * 工作区、状态存储、各能力开关 —— 对照代码理解 HarnessAgent 到底包装了什么。
 * compactionStatus 观察压缩效果：多聊几轮（消息数超过触发阈值）后，
 * summary 出现、messageCount 回落，就是压缩发生了。</p>
 */
@Service
public class LabHarnessAgentService {

    private final HarnessAgent labHarnessAgent;
    private final Model labModel;
    private final HarnessLabProperties properties;
    private final Duration timeout;

    public LabHarnessAgentService(
            HarnessAgent labHarnessAgent,
            Model labModel,
            HarnessLabProperties properties) {
        this.labHarnessAgent = labHarnessAgent;
        this.labModel = labModel;
        this.properties = properties;
        this.timeout = Duration.ofSeconds(properties.getTimeoutSeconds());
    }

    /**
     * 全能力主 Agent 对话（压缩与记忆在后台自动工作）
     */
    public LabChatResponse chat(LabChatRequest request) {
        RuntimeContext ctx = buildContext(request);
        long start = System.currentTimeMillis();
        Msg answer = labHarnessAgent
                .call(List.of(new UserMessage(request.getMessage())), ctx)
                .block(timeout);
        return new LabChatResponse(
                labHarnessAgent.getName(),
                request.getSessionId(),
                answer == null ? "" : answer.getTextContent(),
                System.currentTimeMillis() - start);
    }

    /**
     * 架构总览：把 HarnessAgent 的内部装配导出成可读结构
     */
    public Map<String, Object> architecture() {
        Map<String, Object> root = new LinkedHashMap<String, Object>();

        Map<String, Object> kernel = new LinkedHashMap<String, Object>();
        kernel.put("type", "ReActAgent（推理-行动循环内核）");
        kernel.put("name", labHarnessAgent.getDelegate().getName());
        kernel.put("model", labModel.getModelName());
        kernel.put("maxIters", 8);
        root.put("kernel", kernel);

        // 中间件链：order 越大越靠外（洋葱模型），含 Harness 自动装配的内部中间件
        List<Map<String, Object>> middlewares = new ArrayList<Map<String, Object>>();
        for (MiddlewareBase middleware : labHarnessAgent.getDelegate().getMiddlewares()) {
            Map<String, Object> entry = new LinkedHashMap<String, Object>();
            entry.put("class", middleware.getClass().getSimpleName());
            entry.put("order", middleware.order());
            middlewares.add(entry);
        }
        root.put("middlewares", middlewares);

        root.put("tools", new ArrayList<String>(new TreeSet<String>(labHarnessAgent.getToolkit().getToolNames())));
        root.put("workspace", labHarnessAgent.getWorkspaceManager().getWorkspace().toString());
        root.put("stateStore", "JsonFileAgentStateStore -> " + properties.getStateDirectory());

        // 能力开关说明：与装配代码一一对应，后续步骤打开新能力时同步更新
        Map<String, Object> features = new LinkedHashMap<String, Object>();
        features.put("compaction", "开启：消息数 >= " + HarnessLabConfiguration.COMPACTION_TRIGGER_MESSAGES
                + " 触发，保留最近 " + HarnessLabConfiguration.COMPACTION_KEEP_MESSAGES + " 条原文");
        features.put("memory", "开启：每轮结束抽取记忆（FlushTrigger.always），memory_save / memory_search / memory_get 工具可用");
        features.put("filesystem", "开启：LocalFilesystemSpec SANDBOXED 模式，按用户隔离（IsolationScope.USER）");
        features.put("workspaceContext", "开启：AGENTS.md 自动注入系统提示");
        features.put("shell", "本 Agent 关闭（lab-permission 与 lab-sandbox 演示 shell 工具）");
        features.put("subagents", "本 Agent 关闭（lab-orchestrator 演示子 Agent 派发）");
        features.put("skills", "本 Agent 关闭（lab-orchestrator 演示工作区技能加载）");
        features.put("planMode", "本 Agent 关闭（lab-planner 演示计划模式 + plan_exit 确认）");
        features.put("channel", "开启：labGateway 把本 Agent 注册为主 Agent，labChatUiChannel 经网关路由对话（/harness/channel）");
        root.put("features", features);

        // 学习台全部 Agent 一览
        List<String> agents = new ArrayList<String>();
        agents.add("lab-bare-react：裸 ReActAgent 内核对照组");
        agents.add("lab-core：HarnessAgent 干净底座（关闭高级能力）");
        agents.add("lab-intent：结构化输出意图分类器");
        agents.add("lab-permission：权限系统 + HITL 演示");
        agents.add("lab-harness：全能力主 Agent（本接口）");
        agents.add("lab-shared：远程共享文件系统演示（InMemoryStore + GLOBAL）");
        agents.add("lab-sandbox：Docker 沙箱演示（条件装配，sandbox-enabled=true 才存在）");
        agents.add("lab-orchestrator：子 Agent 编排 + 工作区技能演示");
        agents.add("lab-planner：计划模式演示（PLAN 只读 → plan_exit 确认 → BUILD 执行）");
        agents.add("Channel/Gateway：labGateway + labChatUiChannel 把 lab-harness 作为主 Agent 经通道路由（/harness/channel）");
        root.put("agents", agents);
        return root;
    }

    /**
     * 压缩状态：当前会话的消息数、摘要与阈值配置。
     * 压缩摘要不在 AgentState.summary 字段，而是上下文里一条名为
     * __compaction_summary__ 的特殊消息（ConversationCompactor.SUMMARY_MSG_NAME）。
     */
    public CompactionStatusVo compactionStatus(String userId, String sessionId) {
        AgentState state = labHarnessAgent.getDelegate()
                .getAgentState(normalizeUser(userId), sessionId);
        String summary = "";
        for (Msg msg : state.getContext()) {
            if ("__compaction_summary__".equals(msg.getName())) {
                summary = msg.getTextContent() == null ? "" : msg.getTextContent();
                break;
            }
        }
        CompactionStatusVo vo = new CompactionStatusVo();
        vo.setSessionId(sessionId);
        vo.setTriggerMessages(HarnessLabConfiguration.COMPACTION_TRIGGER_MESSAGES);
        vo.setKeepMessages(HarnessLabConfiguration.COMPACTION_KEEP_MESSAGES);
        vo.setMessageCount(state.getContext().size());
        vo.setCompacted(!summary.isEmpty());
        vo.setSummary(summary);
        return vo;
    }

    private RuntimeContext buildContext(LabChatRequest request) {
        return RuntimeContext.builder()
                .userId(normalizeUser(request.getUserId()))
                .sessionId(request.getSessionId())
                .build();
    }

    private String normalizeUser(String userId) {
        return userId == null || userId.trim().isEmpty() ? "local-demo-user" : userId.trim();
    }
}