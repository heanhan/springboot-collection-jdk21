package com.example.spring.ai.model.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 普通问答和流式问答共用的请求参数。
 */
public class ChatRequest
{
    /**
     * 用户问题。限制长度可以避免误把大段文档直接作为聊天内容发送。
     */
    @NotBlank(message = "message 不能为空")
    @Size(max = 4000, message = "message 最多 4000 个字符")
    private String message;

    /**
     * 可选系统提示词，用于定义模型角色和回答约束。
     */
    @Size(max = 2000, message = "systemPrompt 最多 2000 个字符")
    private String systemPrompt;

    /**
     * 采样温度。越低通常越稳定，越高通常越有发散性。
     */
    @DecimalMin(value = "0.0", message = "temperature 不能小于 0")
    @DecimalMax(value = "2.0", message = "temperature 不能大于 2")
    private Double temperature;

    /**
     * 最大输出 Token 数。不同模型对参数名称的兼容性可能不同。
     */
    @Min(value = 1, message = "maxTokens 不能小于 1")
    @Max(value = 4096, message = "maxTokens 不能大于 4096")
    private Integer maxTokens;

    /**
     * 可选会话编号。传入时沿用该会话的历史，不传时由服务生成新的会话编号。
     */
    @Size(max = 100, message = "conversationId 最多 100 个字符")
    private String conversationId;

    public String getMessage()
    {
        return message;
    }

    public void setMessage(String message)
    {
        this.message = message;
    }

    public String getSystemPrompt()
    {
        return systemPrompt;
    }

    public void setSystemPrompt(String systemPrompt)
    {
        this.systemPrompt = systemPrompt;
    }

    public Double getTemperature()
    {
        return temperature;
    }

    public void setTemperature(Double temperature)
    {
        this.temperature = temperature;
    }

    public Integer getMaxTokens()
    {
        return maxTokens;
    }

    public void setMaxTokens(Integer maxTokens)
    {
        this.maxTokens = maxTokens;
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
