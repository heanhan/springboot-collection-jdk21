package com.example.agentscope.harness.controller;

import com.example.agentscope.harness.model.LabChatRequest;
import com.example.agentscope.harness.model.PendingToolCall;
import com.example.agentscope.harness.model.PermissionChatResponse;
import com.example.agentscope.harness.model.PermissionConfirmRequest;
import com.example.agentscope.harness.model.PermissionModeRequest;
import com.example.agentscope.harness.model.PermissionRulesVo;
import com.example.agentscope.harness.service.LabPermissionService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 知识点 5：Permission System（权限系统 + HITL 人工确认）
 *
 * <p>典型体验顺序：
 * <br>1）POST /chat 让它「把成都美食写入 chengdu.md」→ write_file 命中 ASK 规则，
 * 返回 WAITING_CONFIRM 与 pendingTools；
 * <br>2）POST /confirm 带上 toolCallId + approved=true → 恢复执行并写入文件；
 * 换成 approved=false → 工具被拒绝，模型解释原因；
 * <br>3）POST /mode 切到 EXPLORE 再让它写文件 → 直接拒绝（只读模式）；
 * <br>4）让它「用 edit_file 修改笔记」→ DENY 规则直接拦截。</p>
 */
@RestController
@RequestMapping("/harness/permission")
public class PermissionController {

    @Resource
    private LabPermissionService labPermissionService;

    /**
     * 权限演示对话（可能暂停等待确认）
     */
    @PostMapping("/chat")
    public PermissionChatResponse chat(@Valid @RequestBody LabChatRequest request) {
        return labPermissionService.chat(request);
    }

    /**
     * 查看当前会话待确认的工具调用
     */
    @GetMapping("/pending")
    public List<PendingToolCall> pending(
            @RequestParam(defaultValue = "local-demo-user") String userId,
            @RequestParam String sessionId) {
        return labPermissionService.pending(userId, sessionId);
    }

    /**
     * HITL 确认：同意 / 拒绝某个暂停中的工具调用并恢复执行
     */
    @PostMapping("/confirm")
    public PermissionChatResponse confirm(@Valid @RequestBody PermissionConfirmRequest request) {
        return labPermissionService.confirm(request);
    }

    /**
     * 查询会话当前权限模式
     */
    @GetMapping("/mode")
    public String mode(
            @RequestParam(defaultValue = "local-demo-user") String userId,
            @RequestParam String sessionId) {
        return labPermissionService.getMode(userId, sessionId);
    }

    /**
     * 切换会话权限模式：DEFAULT / ACCEPT_EDITS / EXPLORE / BYPASS / DONT_ASK
     */
    @PostMapping("/mode")
    public String switchMode(@Valid @RequestBody PermissionModeRequest request) {
        return labPermissionService.setMode(request);
    }

    /**
     * 查看会话生效的全部权限规则
     */
    @GetMapping("/rules")
    public PermissionRulesVo rules(
            @RequestParam(defaultValue = "local-demo-user") String userId,
            @RequestParam String sessionId) {
        return labPermissionService.rules(userId, sessionId);
    }
}