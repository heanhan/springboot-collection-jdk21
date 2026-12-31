package com.example.agentscope.harness.controller;

import com.example.agentscope.harness.model.LabChatRequest;
import com.example.agentscope.harness.model.PendingToolCall;
import com.example.agentscope.harness.model.PermissionChatResponse;
import com.example.agentscope.harness.model.PermissionConfirmRequest;
import com.example.agentscope.harness.service.LabPlanService;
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
 * 知识点 16：Plan Mode（计划模式 + plan_exit 人工确认）
 *
 * <p>典型体验顺序：
 * <br>1）POST /chat「帮我规划成都两日游，先出计划」→ Agent plan_enter 进入 PLAN，
 * plan_write 写计划后 plan_exit 命中 ASK，返回 WAITING_CONFIRM 与 pendingTools；
 * <br>2）GET /phase 看到 planModeActive=true（PLAN 阶段）；
 * <br>3）POST /confirm approved=true → 进入 BUILD，Agent 用 write_file 把行程落成文件；
 * 换成 approved=false → 留在 PLAN 继续修改；
 * <br>4）再 GET /phase 看到 planModeActive=false（BUILD 阶段）。</p>
 */
@RestController
@RequestMapping("/harness/planner")
public class PlanController {

    @Resource
    private LabPlanService labPlanService;

    /**
     * 计划演示对话（plan_exit 时暂停等待确认）
     */
    @PostMapping("/chat")
    public PermissionChatResponse chat(@Valid @RequestBody LabChatRequest request) {
        return labPlanService.chat(request);
    }

    /**
     * 查看待确认的 plan_exit 调用
     */
    @GetMapping("/pending")
    public List<PendingToolCall> pending(
            @RequestParam(defaultValue = "local-demo-user") String userId,
            @RequestParam String sessionId) {
        return labPlanService.pending(userId, sessionId);
    }

    /**
     * 批准 / 拒绝 plan_exit：批准进入 BUILD 执行，拒绝留在 PLAN
     */
    @PostMapping("/confirm")
    public PermissionChatResponse confirm(@Valid @RequestBody PermissionConfirmRequest request) {
        return labPlanService.confirm(request);
    }

    /**
     * 观察当前会话阶段：PLAN（只读计划）/ BUILD（可写执行）
     */
    @GetMapping("/phase")
    public Map<String, Object> phase(
            @RequestParam(defaultValue = "local-demo-user") String userId,
            @RequestParam String sessionId) {
        return labPlanService.phase(userId, sessionId);
    }
}