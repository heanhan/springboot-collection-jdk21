package com.example.agentscope.harness.service;

import com.example.agentscope.harness.config.HarnessLabProperties;
import com.example.agentscope.harness.model.AgentStateViewVo;
import com.example.agentscope.harness.model.StateClearRequest;
import io.agentscope.core.ReActAgent;
import io.agentscope.core.message.Msg;
import io.agentscope.core.state.AgentState;
import io.agentscope.harness.agent.HarnessAgent;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * 知识点 上下文与 AgentState：会话状态观察 / 清理 / 持久化文件查看
 *
 * <p>AgentState 按 (agentId, userId, sessionId) 隔离，里面装着：
 * 上下文消息列表（用户 / 助手 / 工具结果）、当前推理轮次、摘要、
 * 权限上下文、工具上下文、任务与计划模式上下文。
 * JsonFileAgentStateStore 把它序列化成 JSON 文件，应用重启后自动恢复 ——
 * 这就是「关掉服务再打开，Agent 还记得上次聊了什么」的原理。</p>
 */
@Service
public class LabAgentStateService {

    /**
     * 状态视图里单条消息文本的最大长度，超出截断（完整内容看状态 JSON 文件）
     */
    private static final int TEXT_PREVIEW_LIMIT = 300;

    private final HarnessAgent labCoreAgent;
    private final HarnessAgent labPermissionAgent;
    private final HarnessAgent labHarnessAgent;
    private final HarnessAgent labOrchestratorAgent;
    private final HarnessAgent labPlannerAgent;
    private final ReActAgent labBareAgent;
    private final HarnessLabProperties properties;

    public LabAgentStateService(
            HarnessAgent labCoreAgent,
            HarnessAgent labPermissionAgent,
            HarnessAgent labHarnessAgent,
            HarnessAgent labOrchestratorAgent,
            HarnessAgent labPlannerAgent,
            ReActAgent labBareAgent,
            HarnessLabProperties properties) {
        this.labCoreAgent = labCoreAgent;
        this.labPermissionAgent = labPermissionAgent;
        this.labHarnessAgent = labHarnessAgent;
        this.labOrchestratorAgent = labOrchestratorAgent;
        this.labPlannerAgent = labPlannerAgent;
        this.labBareAgent = labBareAgent;
        this.properties = properties;
    }

    /**
     * 查看某个会话的 AgentState
     */
    public AgentStateViewVo view(String agent, String userId, String sessionId) {
        ReActAgent target = resolveAgent(agent);
        AgentState state = target.getAgentState(normalizeUser(userId), sessionId);

        AgentStateViewVo vo = new AgentStateViewVo();
        vo.setAgentName(target.getName());
        vo.setUserId(state.getUserId());
        vo.setSessionId(state.getSessionId());
        vo.setCurIter(state.getCurIter());
        vo.setSummary(state.getSummary());
        vo.setPermissionMode(state.getPermissionContext() == null
                ? "" : state.getPermissionContext().getMode().name());

        List<AgentStateViewVo.MessageView> messages = new ArrayList<AgentStateViewVo.MessageView>();
        for (Msg msg : state.getContext()) {
            String text = msg.getTextContent();
            if (text == null) {
                text = "";
            }
            if (text.length() > TEXT_PREVIEW_LIMIT) {
                text = text.substring(0, TEXT_PREVIEW_LIMIT) + "...(截断)";
            }
            messages.add(new AgentStateViewVo.MessageView(
                    String.valueOf(msg.getRole()), msg.getName(), text));
        }
        vo.setMessageCount(messages.size());
        vo.setMessages(messages);
        return vo;
    }

    /**
     * 清空会话上下文（磁盘上的状态文件同步更新）
     */
    public void clear(StateClearRequest request) {
        ReActAgent target = resolveAgent(request.getAgent());
        target.clearContext(normalizeUser(request.getUserId()), request.getSessionId());
    }

    /**
     * 列出状态存储目录下的持久化文件，直观看到「状态落在哪些文件里」
     */
    public List<Map<String, Object>> stateFiles() {
        Path root = Path.of(properties.getStateDirectory());
        if (!Files.exists(root)) {
            return List.of();
        }
        List<Map<String, Object>> files = new ArrayList<Map<String, Object>>();
        try (Stream<Path> walk = Files.walk(root)) {
            List<Path> regularFiles = walk.filter(Files::isRegularFile).sorted().toList();
            for (Path file : regularFiles) {
                Map<String, Object> entry = new LinkedHashMap<String, Object>();
                entry.put("path", root.relativize(file).toString());
                entry.put("sizeBytes", Files.size(file));
                files.add(entry);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("读取状态目录失败：" + root, exception);
        }
        return files;
    }

    private ReActAgent resolveAgent(String agent) {
        if ("permission".equals(agent)) {
            return labPermissionAgent.getDelegate();
        }
        if ("harness".equals(agent)) {
            return labHarnessAgent.getDelegate();
        }
        if ("orchestrator".equals(agent)) {
            return labOrchestratorAgent.getDelegate();
        }
        if ("planner".equals(agent)) {
            return labPlannerAgent.getDelegate();
        }
        if ("bare".equals(agent)) {
            return labBareAgent;
        }
        if ("core".equals(agent) || agent == null || agent.trim().isEmpty()) {
            return labCoreAgent.getDelegate();
        }
        throw new IllegalArgumentException("未知 agent：" + agent
                + "，可选值 core / permission / harness / orchestrator / planner / bare");
    }

    private String normalizeUser(String userId) {
        return userId == null || userId.trim().isEmpty() ? "local-demo-user" : userId.trim();
    }
}