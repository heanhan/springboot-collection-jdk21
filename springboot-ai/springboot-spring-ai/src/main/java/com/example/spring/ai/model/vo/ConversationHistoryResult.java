package com.example.spring.ai.model.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 会话历史查询结果。
 */
public class ConversationHistoryResult
{
    private String conversationId;
    private List<ConversationMessageView> messages = new ArrayList<ConversationMessageView>();
    private int messageCount;

    public String getConversationId()
    {
        return conversationId;
    }

    public void setConversationId(String conversationId)
    {
        this.conversationId = conversationId;
    }

    public List<ConversationMessageView> getMessages()
    {
        return messages;
    }

    public void setMessages(List<ConversationMessageView> messages)
    {
        this.messages = messages;
        this.messageCount = messages.size();
    }

    public int getMessageCount()
    {
        return messageCount;
    }

    public void setMessageCount(int messageCount)
    {
        this.messageCount = messageCount;
    }
}
