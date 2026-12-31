package com.example.agentscope.harness.controller;

import com.example.agentscope.harness.model.AgentStateViewVo;
import com.example.agentscope.harness.model.StateClearRequest;
import com.example.agentscope.harness.service.LabAgentStateService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 知识点 7：上下文与 AgentState
 *
 * <p>/view 观察会话上下文（聊几轮后再看，消息列表会增长）；
 * /files 看状态落盘文件；/clear 清空上下文。
 * 重启应用后再 /view 同一会话，上下文仍在 —— 验证持久化恢复。</p>
 */
@RestController
@RequestMapping("/harness/state")
public class AgentStateController {

    @Resource
    private LabAgentStateService labAgentStateService;

    /**
     * 查看会话状态（agent=core / permission / bare）
     */
    @GetMapping("/view")
    public AgentStateViewVo view(
            @RequestParam(defaultValue = "core") String agent,
            @RequestParam(defaultValue = "local-demo-user") String userId,
            @RequestParam String sessionId) {
        return labAgentStateService.view(agent, userId, sessionId);
    }

    /**
     * 清空会话上下文
     */
    @PostMapping("/clear")
    public String clear(@Valid @RequestBody StateClearRequest request) {
        labAgentStateService.clear(request);
        return "已清空 " + request.getAgent() + " 会话 " + request.getSessionId() + " 的上下文";
    }

    /**
     * 列出状态存储目录下的持久化文件
     */
    @GetMapping("/files")
    public List<Map<String, Object>> files() {
        return labAgentStateService.stateFiles();
    }
}