package com.example.agentscope.harness.service;

import com.example.agentscope.harness.config.HarnessLabProperties;
import com.example.agentscope.harness.model.LabChatRequest;
import com.example.agentscope.harness.model.LabChatResponse;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.UserMessage;
import io.agentscope.core.skill.AgentSkill;
import io.agentscope.core.skill.repository.AgentSkillRepository;
import io.agentscope.harness.agent.HarnessAgent;
import io.agentscope.harness.agent.subagent.SubagentDeclaration;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * 知识点 14 子 Agent Subagent + 15 技能 Skill
 *
 * <p>chat 走编排 Agent：模型用 agent_spawn 把任务派给 weather-researcher / budget-analyst，
 * 子 Agent 各自调继承来的工具完成后返回，父 Agent 汇总；需要方法论时加载 travel-planning 技能。</p>
 *
 * <p>subagents 导出声明好的子 Agent（名字 / 职责 / 工具白名单 / 模式）；
 * skills 导出框架实际发现的技能（来自工作区 skills/&lt;name&gt;/SKILL.md）；
 * tools 导出编排 Agent 注册的工具面，能看到 agent_spawn / task_output / load_skill_through_path 等。</p>
 */
@Service
public class LabOrchestratorService {

    private final HarnessAgent labOrchestratorAgent;
    private final SubagentDeclaration labWeatherSubagent;
    private final SubagentDeclaration labBudgetSubagent;
    private final Duration timeout;

    public LabOrchestratorService(
            HarnessAgent labOrchestratorAgent,
            SubagentDeclaration labWeatherSubagent,
            SubagentDeclaration labBudgetSubagent,
            HarnessLabProperties properties) {
        this.labOrchestratorAgent = labOrchestratorAgent;
        this.labWeatherSubagent = labWeatherSubagent;
        this.labBudgetSubagent = labBudgetSubagent;
        this.timeout = Duration.ofSeconds(properties.getTimeoutSeconds());
    }

    /**
     * 编排对话：让 Agent 派发子 Agent 查天气 / 算预算并汇总，或加载技能排行程
     */
    public LabChatResponse chat(LabChatRequest request) {
        RuntimeContext ctx = RuntimeContext.builder()
                .userId(normalizeUser(request.getUserId()))
                .sessionId(request.getSessionId())
                .build();
        long start = System.currentTimeMillis();
        Msg answer = labOrchestratorAgent
                .call(List.of(new UserMessage(request.getMessage())), ctx)
                .block(timeout);
        return new LabChatResponse(
                labOrchestratorAgent.getName(),
                request.getSessionId(),
                answer == null ? "" : answer.getTextContent(),
                System.currentTimeMillis() - start);
    }

    /**
     * 导出声明的子 Agent：名字 / 职责 / 继承工具白名单 / 模式
     */
    public List<Map<String, Object>> subagents() {
        List<Map<String, Object>> list = new ArrayList<Map<String, Object>>();
        list.add(describeSubagent(labWeatherSubagent));
        list.add(describeSubagent(labBudgetSubagent));
        return list;
    }

    /**
     * 导出框架实际发现的技能（名字 + 描述），来自工作区 skills/ 下的 SKILL.md
     */
    public List<Map<String, Object>> skills() {
        List<Map<String, Object>> list = new ArrayList<Map<String, Object>>();
        // 多个技能仓库可能发现同一个技能，按名字去重
        java.util.Set<String> seen = new java.util.HashSet<String>();
        for (AgentSkillRepository repository : labOrchestratorAgent.getSkillRepositories()) {
            for (String name : repository.getAllSkillNames()) {
                if (!seen.add(name)) {
                    continue;
                }
                AgentSkill skill = repository.getSkill(name);
                Map<String, Object> entry = new LinkedHashMap<String, Object>();
                entry.put("name", name);
                entry.put("description", skill == null ? "" : skill.getDescription());
                entry.put("loadTool", "load_skill_through_path(skillId=\"" + name + "\", path=\"SKILL.md\")");
                list.add(entry);
            }
        }
        return list;
    }

    /**
     * 导出编排 Agent 的工具面：能看到子 Agent 派发与技能加载工具
     */
    public List<String> tools() {
        return new ArrayList<String>(new TreeSet<String>(labOrchestratorAgent.getToolkit().getToolNames()));
    }

    private Map<String, Object> describeSubagent(SubagentDeclaration declaration) {
        Map<String, Object> entry = new LinkedHashMap<String, Object>();
        entry.put("name", declaration.getName());
        entry.put("description", declaration.getDescription());
        entry.put("mode", declaration.getMode().name());
        entry.put("inheritedTools", declaration.getTools());
        entry.put("model", "继承父 Agent 模型（未单独指定）");
        return entry;
    }

    private String normalizeUser(String userId) {
        return userId == null || userId.trim().isEmpty() ? "local-demo-user" : userId.trim();
    }
}