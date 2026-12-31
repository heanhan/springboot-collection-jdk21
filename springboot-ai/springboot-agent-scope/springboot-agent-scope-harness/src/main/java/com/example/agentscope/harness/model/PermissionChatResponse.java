package com.example.agentscope.harness.model;

import java.util.List;

/**
 * 权限演示对话结果
 *
 * <p>status 两种取值：
 * <br>COMPLETED —— 本轮推理正常结束，answer 是最终回答；
 * <br>WAITING_CONFIRM —— 命中 ASK 规则，Agent 已暂停，pendingTools 列出待确认调用，
 * 需要调用 /harness/permission/confirm 逐个审批后继续。</p>
 */
public class PermissionChatResponse {

    private String agentName;

    private String sessionId;

    private String status;

    private String answer;

    private List<PendingToolCall> pendingTools;

    private long elapsedMillis;

    public PermissionChatResponse() {
    }

    public PermissionChatResponse(
            String agentName,
            String sessionId,
            String status,
            String answer,
            List<PendingToolCall> pendingTools,
            long elapsedMillis) {
        this.agentName = agentName;
        this.sessionId = sessionId;
        this.status = status;
        this.answer = answer;
        this.pendingTools = pendingTools;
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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }

    public List<PendingToolCall> getPendingTools() {
        return pendingTools;
    }

    public void setPendingTools(List<PendingToolCall> pendingTools) {
        this.pendingTools = pendingTools;
    }

    public long getElapsedMillis() {
        return elapsedMillis;
    }

    public void setElapsedMillis(long elapsedMillis) {
        this.elapsedMillis = elapsedMillis;
    }
}