package com.example.agentscope.harness.model;

/**
 * 中间件拦截记录：LabAuditMiddleware 每经过一个拦截点就追加一条，
 * 通过 /harness/middleware/trace 接口回看，用于理解洋葱模型的执行顺序。
 */
public class MiddlewareTraceEntry {

    /**
     * 拦截点：onAgent / onReasoning / onActing / onModelCall
     */
    private String phase;

    /**
     * 被拦截的 Agent 名称
     */
    private String agentName;

    /**
     * 会话 ID
     */
    private String sessionId;

    /**
     * 明细说明，例如消息条数、工具名列表、模型名
     */
    private String detail;

    /**
     * 该拦截点内部（含下游）耗时毫秒；进入时记录为 -1
     */
    private long costMillis;

    /**
     * 记录时间戳（yyyy-MM-dd HH:mm:ss.SSS）
     */
    private String timestamp;

    public MiddlewareTraceEntry() {
    }

    public MiddlewareTraceEntry(String phase, String agentName, String sessionId,
                                String detail, long costMillis, String timestamp) {
        this.phase = phase;
        this.agentName = agentName;
        this.sessionId = sessionId;
        this.detail = detail;
        this.costMillis = costMillis;
        this.timestamp = timestamp;
    }

    public String getPhase() {
        return phase;
    }

    public void setPhase(String phase) {
        this.phase = phase;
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

    public String getDetail() {
        return detail;
    }

    public void setDetail(String detail) {
        this.detail = detail;
    }

    public long getCostMillis() {
        return costMillis;
    }

    public void setCostMillis(long costMillis) {
        this.costMillis = costMillis;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }
}