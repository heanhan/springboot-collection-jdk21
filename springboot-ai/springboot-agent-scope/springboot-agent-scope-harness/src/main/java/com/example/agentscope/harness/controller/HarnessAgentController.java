package com.example.agentscope.harness.controller;

import com.example.agentscope.harness.model.CompactionStatusVo;
import com.example.agentscope.harness.model.LabChatRequest;
import com.example.agentscope.harness.model.LabChatResponse;
import com.example.agentscope.harness.service.LabHarnessAgentService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 知识点 8/9：Harness 架构与上下文压缩
 *
 * <p>/architecture 导出 lab-harness 内部装配；
 * /chat 连续多轮对话（同一 sessionId），消息数超过阈值后触发压缩；
 * /compaction 观察压缩状态：summary 出现、messageCount 回落即压缩发生。</p>
 */
@RestController
@RequestMapping("/harness/harness")
public class HarnessAgentController {

    @Resource
    private LabHarnessAgentService labHarnessAgentService;

    /**
     * 全能力主 Agent 对话
     */
    @PostMapping("/chat")
    public LabChatResponse chat(@Valid @RequestBody LabChatRequest request) {
        return labHarnessAgentService.chat(request);
    }

    /**
     * Harness 架构总览
     */
    @GetMapping("/architecture")
    public Map<String, Object> architecture() {
        return labHarnessAgentService.architecture();
    }

    /**
     * 上下文压缩状态
     */
    @GetMapping("/compaction")
    public CompactionStatusVo compaction(
            @RequestParam(defaultValue = "local-demo-user") String userId,
            @RequestParam String sessionId) {
        return labHarnessAgentService.compactionStatus(userId, sessionId);
    }
}