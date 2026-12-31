package com.example.agentscope.harness.model;

/**
 * 工具直调结果
 */
public class ToolCallResponse {

    private String toolName;

    private String state;

    private String output;

    private long elapsedMillis;

    public ToolCallResponse() {
    }

    public ToolCallResponse(String toolName, String state, String output, long elapsedMillis) {
        this.toolName = toolName;
        this.state = state;
        this.output = output;
        this.elapsedMillis = elapsedMillis;
    }

    public String getToolName() {
        return toolName;
    }

    public void setToolName(String toolName) {
        this.toolName = toolName;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public String getOutput() {
        return output;
    }

    public void setOutput(String output) {
        this.output = output;
    }

    public long getElapsedMillis() {
        return elapsedMillis;
    }

    public void setElapsedMillis(long elapsedMillis) {
        this.elapsedMillis = elapsedMillis;
    }
}