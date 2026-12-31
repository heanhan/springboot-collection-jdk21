package com.example.agentscope.harness.model;

/**
 * 学习台通用对话响应
 */
public class LabChatResponse {

    /**
     * 实际处理请求的 Agent 名称
     */
    private String agentName;

    /**
     * 会话 ID
     */
    private String sessionId;

    /**
     * 模型回答文本
     */
    private String answer;

    /**
     * 本次调用耗时毫秒
     */
    private long elapsedMillis;

    public LabChatResponse() {
    }

    public LabChatResponse(String agentName, String sessionId, String answer, long elapsedMillis) {
        this.agentName = agentName;
        this.sessionId = sessionId;
        this.answer = answer;
        this.elapsedMillis = elapsedMillis;
    }

    public String getAgentName() {
        return agentName;
    }

    public void setAgentName(String agentName) {
        this.agentName = agentName;
    }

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

    public long getElapsedMillis() {
        return elapsedMillis;
    }

    public void setElapsedMillis(long elapsedMillis) {
        this.elapsedMillis = elapsedMillis;
    }
}