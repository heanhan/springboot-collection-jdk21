package com.example.agentscope.harness.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * HITL 确认请求：对某个暂停中的工具调用给出「同意 / 拒绝」
 */
public class PermissionConfirmRequest {

    @Pattern(regexp = "^[A-Za-z0-9_-]*$", message = "userId 只允许字母数字下划线中划线")
    private String userId = "local-demo-user";

    @NotBlank(message = "sessionId 不能为空")
    @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "sessionId 只允许字母数字下划线中划线")
    private String sessionId;

    @NotBlank(message = "toolCallId 不能为空")
    private String toolCallId;

    /**
     * true 同意执行；false 拒绝（框架会把拒绝结果写回上下文，模型继续推理）
     */
    private boolean approved;

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getToolCallId() {
        return toolCallId;
    }

    public void setToolCallId(String toolCallId) {
        this.toolCallId = toolCallId;
    }

    public boolean isApproved() {
        return approved;
    }

    public void setApproved(boolean approved) {
        this.approved = approved;
    }
}