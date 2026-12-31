package com.example.agentscope.harness.model;

import java.util.List;

/**
 * AgentState 会话状态视图
 *
 * <p>AgentState 是「一个会话的全部记忆」：上下文消息列表、推理轮次、
 * 权限上下文、摘要等，由 JsonFileAgentStateStore 持久化到磁盘，重启可恢复。</p>
 */
public class AgentStateViewVo {

    private String agentName;

    private String userId;

    private String sessionId;

    private int curIter;

    private String summary;

    private String permissionMode;

    private int messageCount;

    private List<MessageView> messages;

    public AgentStateViewVo() {
    }

    public String getAgentName() {
        return agentName;
    }

    public void setAgentName(String agentName) {
        this.agentName = agentName;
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

    public int getCurIter() {
        return curIter;
    }

    public void setCurIter(int curIter) {
        this.curIter = curIter;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getPermissionMode() {
        return permissionMode;
    }

    public void setPermissionMode(String permissionMode) {
        this.permissionMode = permissionMode;
    }

    public int getMessageCount() {
        return messageCount;
    }

    public void setMessageCount(int messageCount) {
        this.messageCount = messageCount;
    }

    public List<MessageView> getMessages() {
        return messages;
    }

    public void setMessages(List<MessageView> messages) {
        this.messages = messages;
    }

    /**
     * 上下文里单条消息的可读视图（长文本截断，完整内容看状态 JSON 文件）
     */
    public static class MessageView {

        private String role;

        private String name;

        private String text;

        public MessageView() {
        }

        public MessageView(String role, String name, String text) {
            this.role = role;
            this.name = name;
            this.text = text;
        }

        public String getRole() {
            return role;
        }

        public void setRole(String role) {
            this.role = role;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getText() {
            return text;
        }

        public void setText(String text) {
            this.text = text;
        }
    }
}