package com.example.spring.ai.model.vo;

/**
 * 普通问答结果，同时保留模型、结束原因和 Token 用量，便于学习排查。
 */
public class ChatResult
{
    private String model;
    private String answer;
    private String finishReason;
    private TokenUsage usage;
    private long durationMillis;

    public String getModel()
    {
        return model;
    }

    public void setModel(String model)
    {
        this.model = model;
    }

    public String getAnswer()
    {
        return answer;
    }

    public void setAnswer(String answer)
    {
        this.answer = answer;
    }

    public String getFinishReason()
    {
        return finishReason;
    }

    public void setFinishReason(String finishReason)
    {
        this.finishReason = finishReason;
    }

    public TokenUsage getUsage()
    {
        return usage;
    }

    public void setUsage(TokenUsage usage)
    {
        this.usage = usage;
    }

    public long getDurationMillis()
    {
        return durationMillis;
    }

    public void setDurationMillis(long durationMillis)
    {
        this.durationMillis = durationMillis;
    }

    /**
     * Token 用量。兼容服务不返回用量时，对应字段保持为空。
     */
    public static class TokenUsage
    {
        private Integer promptTokens;
        private Integer completionTokens;
        private Integer totalTokens;

        public Integer getPromptTokens()
        {
            return promptTokens;
        }

        public void setPromptTokens(Integer promptTokens)
        {
            this.promptTokens = promptTokens;
        }

        public Integer getCompletionTokens()
        {
            return completionTokens;
        }

        public void setCompletionTokens(Integer completionTokens)
        {
            this.completionTokens = completionTokens;
        }

        public Integer getTotalTokens()
        {
            return totalTokens;
        }

        public void setTotalTokens(Integer totalTokens)
        {
            this.totalTokens = totalTokens;
        }
    }
}
