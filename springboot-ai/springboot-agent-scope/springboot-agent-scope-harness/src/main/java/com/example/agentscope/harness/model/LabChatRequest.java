package com.example.agentscope.harness.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 学习台通用对话请求
 */
public class LabChatRequest {

    /**
     * 用户 ID：工作区与记忆按用户隔离（IsolationScope.USER），缺省 local-demo-user
     */
    @Size(max = 64, message = "userId 最长 64 个字符")
    @Pattern(regexp = "^[A-Za-z0-9_-]*$", message = "userId 只能包含字母、数字、下划线和短横线")
    private String userId = "local-demo-user";

    /**
     * 会话 ID：同一 sessionId 共享 AgentState 多轮上下文
     */
    @NotBlank(message = "sessionId 不能为空")
    @Size(max = 100, message = "sessionId 最长 100 个字符")
    @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "sessionId 只能包含字母、数字、下划线和短横线")
    private String sessionId;

    /**
     * 用户消息
     */
    @NotBlank(message = "message 不能为空")
    @Size(max = 2000, message = "message 最长 2000 个字符")
    private String message;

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

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}