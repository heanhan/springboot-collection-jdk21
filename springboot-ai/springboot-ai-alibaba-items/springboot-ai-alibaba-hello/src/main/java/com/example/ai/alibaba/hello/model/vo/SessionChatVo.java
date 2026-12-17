package com.example.ai.alibaba.hello.model.vo;

/**
 * 多轮会话出参
 */
public class SessionChatVo {

    /**
     * 会话 ID，下一轮请求带上它即可续聊
     */
    private String sessionId;

    /**
     * 模型回答
     */
    private String answer;

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }
}
