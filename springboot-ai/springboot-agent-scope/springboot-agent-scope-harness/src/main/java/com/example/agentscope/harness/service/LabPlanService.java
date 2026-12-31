package com.example.agentscope.harness.service;

import com.example.agentscope.harness.config.HarnessLabProperties;
import com.example.agentscope.harness.model.LabChatRequest;
import com.example.agentscope.harness.model.PendingToolCall;
import com.example.agentscope.harness.model.PermissionChatResponse;
import com.example.agentscope.harness.model.PermissionConfirmRequest;
import io.agentscope.harness.agent.HarnessAgent;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 知识点 16 计划模式 Plan Mode
 *
 * <p>计划模式把 Agent 工作分成两阶段：
 * <br>PLAN（计划）：只读调研 + plan_write 写计划，写业务文件 / 执行命令被合成 DENIED 拦截；
 * <br>BUILD（执行）：plan_exit 经人工确认（ASK）批准后进入，才能 write_file 落地产物。</p>
 *
 * <p>plan_exit 的 checkPermissions 恒返回 ASK，所以暂停 / 恢复与权限系统完全同构，
 * 直接复用通用 LabHitlSession。phase 接口用 HarnessAgent.isPlanModeActive 观察当前阶段。</p>
 */
@Service
public class LabPlanService {

    private final HarnessAgent labPlannerAgent;
    private final LabHitlSession hitl;

    public LabPlanService(HarnessAgent labPlannerAgent, HarnessLabProperties properties) {
        this.labPlannerAgent = labPlannerAgent;
        this.hitl = new LabHitlSession(labPlannerAgent, Duration.ofSeconds(properties.getTimeoutSeconds()));
    }

    /**
     * 计划演示对话：让 Agent 进入计划模式规划，plan_exit 时暂停等待确认
     */
    public PermissionChatResponse chat(LabChatRequest request) {
        return hitl.chat(request.getUserId(), request.getSessionId(), request.getMessage());
    }

    /**
     * 批准 / 拒绝 plan_exit：批准进入 BUILD 执行，拒绝留在 PLAN 继续修改
     */
    public PermissionChatResponse confirm(PermissionConfirmRequest request) {
        return hitl.confirm(request.getUserId(), request.getSessionId(), request.getToolCallId(), request.isApproved());
    }

    /**
     * 查看待确认的 plan_exit 调用
     */
    public List<PendingToolCall> pending(String userId, String sessionId) {
        return hitl.pending(userId, sessionId);
    }

    /**
     * 观察当前会话所处阶段：PLAN（计划中，只读）/ BUILD（执行中，可写）
     */
    public Map<String, Object> phase(String userId, String sessionId) {
        String user = userId == null || userId.trim().isEmpty() ? "local-demo-user" : userId.trim();
        boolean planActive = labPlannerAgent.isPlanModeActive(user, sessionId);
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("sessionId", sessionId);
        root.put("planModeActive", planActive);
        root.put("phase", planActive ? "PLAN（计划阶段：只读调研 + 写计划）" : "BUILD（执行阶段：可写文件落地）");
        return root;
    }
}