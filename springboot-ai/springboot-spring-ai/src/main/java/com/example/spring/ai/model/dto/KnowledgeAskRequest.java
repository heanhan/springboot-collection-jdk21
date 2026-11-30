package com.example.spring.ai.model.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 基于知识库的问答请求。
 * conversationId 用于把同一轮多轮问答关联到同一个会话。
 */
public class KnowledgeAskRequest
{
    @NotBlank(message = "question 不能为空")
    @Size(max = 2000, message = "question 最多 2000 个字符")
    private String question;

    @Min(value = 1, message = "topK 不能小于 1")
    @Max(value = 20, message = "topK 不能大于 20")
    private Integer topK = 5;

    @Size(max = 100, message = "conversationId 最多 100 个字符")
    private String conversationId;

    public String getQuestion()
    {
        return question;
    }

    public void setQuestion(String question)
    {
        this.question = question;
    }

    public Integer getTopK()
    {
        return topK;
    }

    public void setTopK(Integer topK)
    {
        this.topK = topK;
    }

    public String getConversationId()
    {
        return conversationId;
    }

    public void setConversationId(String conversationId)
    {
        this.conversationId = conversationId;
    }
}
