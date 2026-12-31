package com.example.agentscope.harness.model;

/**
 * 上下文压缩状态视图
 *
 * <p>compacted=true 表示已经发生过压缩：旧历史被摘要替换，
 * summary 是压缩产物，messageCount 会明显小于累计对话消息数。</p>
 */
public class CompactionStatusVo {

    private String sessionId;

    private int triggerMessages;

    private int keepMessages;

    private int messageCount;

    private boolean compacted;

    private String summary;

    public CompactionStatusVo() {
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public int getTriggerMessages() {
        return triggerMessages;
    }

    public void setTriggerMessages(int triggerMessages) {
        this.triggerMessages = triggerMessages;
    }

    public int getKeepMessages() {
        return keepMessages;
    }

    public void setKeepMessages(int keepMessages) {
        this.keepMessages = keepMessages;
    }

    public int getMessageCount() {
        return messageCount;
    }

    public void setMessageCount(int messageCount) {
        this.messageCount = messageCount;
    }

    public boolean isCompacted() {
        return compacted;
    }

    public void setCompacted(boolean compacted) {
        this.compacted = compacted;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }
}