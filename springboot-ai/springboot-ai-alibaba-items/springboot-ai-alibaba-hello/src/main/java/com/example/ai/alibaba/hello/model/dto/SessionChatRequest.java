package com.example.ai.alibaba.hello.model.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 多轮会话入参
 */
public class SessionChatRequest {

    /**
     * 会话 ID，同一个 ID 共享历史；为空时由服务端生成新会话
     */
    private String sessionId;

    /**
     * 用户本轮问题
     */
    @NotBlank(message = "message 不能为空")
    private String message;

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
