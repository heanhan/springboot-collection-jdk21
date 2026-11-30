package com.example.spring.ai.model.vo;

import java.time.LocalDateTime;

/**
 * 会话中的一条消息，用于向前端展示完整对话历史。
 */
public class ConversationMessageView
{
    private String role;
    private String content;
    private LocalDateTime createdAt;

    public String getRole()
    {
        return role;
    }

    public void setRole(String role)
    {
        this.role = role;
    }

    public String getContent()
    {
        return content;
    }

    public void setContent(String content)
    {
        this.content = content;
    }

    public LocalDateTime getCreatedAt()
    {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt)
    {
        this.createdAt = createdAt;
    }
}
