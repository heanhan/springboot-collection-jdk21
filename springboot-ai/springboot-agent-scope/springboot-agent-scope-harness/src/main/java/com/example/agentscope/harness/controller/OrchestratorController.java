package com.example.agentscope.harness.controller;

import com.example.agentscope.harness.model.LabChatRequest;
import com.example.agentscope.harness.model.LabChatResponse;
import com.example.agentscope.harness.service.LabOrchestratorService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 知识点 14/15：子 Agent Subagent 与技能 Skill
 *
 * <p>/orchestrator/subagents 看声明的子 Agent；/orchestrator/skills 看发现的技能；
 * /orchestrator/tools 看派发 / 技能加载工具；
 * /orchestrator/chat 让 Agent 派子 Agent 查天气算预算并汇总，或加载技能排行程。</p>
 */
@RestController
public class OrchestratorController {

    @Resource
    private LabOrchestratorService labOrchestratorService;

    /**
     * 声明的子 Agent 一览
     */
    @GetMapping("/harness/orchestrator/subagents")
    public List<Map<String, Object>> subagents() {
        return labOrchestratorService.subagents();
    }

    /**
     * 框架发现的技能一览
     */
    @GetMapping("/harness/orchestrator/skills")
    public List<Map<String, Object>> skills() {
        return labOrchestratorService.skills();
    }

    /**
     * 编排 Agent 工具面（含 agent_spawn / task_output / load_skill_through_path）
     */
    @GetMapping("/harness/orchestrator/tools")
    public List<String> tools() {
        return labOrchestratorService.tools();
    }

    /**
     * 编排对话：派发子 Agent / 加载技能
     */
    @PostMapping("/harness/orchestrator/chat")
    public LabChatResponse chat(@Valid @RequestBody LabChatRequest request) {
        return labOrchestratorService.chat(request);
    }
}