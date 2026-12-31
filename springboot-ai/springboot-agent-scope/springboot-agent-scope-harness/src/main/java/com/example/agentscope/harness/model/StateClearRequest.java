package com.example.agentscope.harness.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 清空会话上下文请求（agent 取值 core / permission / bare）
 */
public class StateClearRequest {

    private String agent = "core";

    @Pattern(regexp = "^[A-Za-z0-9_-]*$", message = "userId 只允许字母数字下划线中划线")
    private String userId = "local-demo-user";

    @NotBlank(message = "sessionId 不能为空")
    @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "sessionId 只允许字母数字下划线中划线")
    private String sessionId;

    public String getAgent() {
        return agent;
    }

    public void setAgent(String agent) {
        this.agent = agent;
    }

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
}