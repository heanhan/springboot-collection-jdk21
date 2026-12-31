package com.example.agentscope.harness.model;

import java.util.Map;

/**
 * 等待人工确认的工具调用（HITL 暂停时返回给调用方）
 *
 * <p>对应 RequireUserConfirmEvent 里的 ToolUseBlock：
 * 确认接口需要原样带回 toolCallId，框架按 id 匹配 ASKING 状态的调用。</p>
 */
public class PendingToolCall {

    private String toolCallId;

    private String toolName;

    private Map<String, Object> input;

    public PendingToolCall() {
    }

    public PendingToolCall(String toolCallId, String toolName, Map<String, Object> input) {
        this.toolCallId = toolCallId;
        this.toolName = toolName;
        this.input = input;
    }

    public String getToolCallId() {
        return toolCallId;
    }

    public void setToolCallId(String toolCallId) {
        this.toolCallId = toolCallId;
    }

    public String getToolName() {
        return toolName;
    }

    public void setToolName(String toolName) {
        this.toolName = toolName;
    }

    public Map<String, Object> getInput() {
        return input;
    }

    public void setInput(Map<String, Object> input) {
        this.input = input;
    }
}