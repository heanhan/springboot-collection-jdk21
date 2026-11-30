package com.example.spring.ai.model.vo;

/**
 * Chat 与 Embedding 两个模型的真实连通性检查结果。
 */
public class ModelCheckResult
{
    private boolean available;
    private ModelStatus chat;
    private ModelStatus embedding;
    private long durationMillis;

    public boolean isAvailable()
    {
        return available;
    }

    public void setAvailable(boolean available)
    {
        this.available = available;
    }

    public ModelStatus getChat()
    {
        return chat;
    }

    public void setChat(ModelStatus chat)
    {
        this.chat = chat;
    }

    public ModelStatus getEmbedding()
    {
        return embedding;
    }

    public void setEmbedding(ModelStatus embedding)
    {
        this.embedding = embedding;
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
     * 单个模型的检查状态。detail 只放安全的教学说明，不放原始异常报文。
     */
    public static class ModelStatus
    {
        private boolean available;
        private String model;
        private String detail;
        private long durationMillis;

        public boolean isAvailable()
        {
            return available;
        }

        public void setAvailable(boolean available)
        {
            this.available = available;
        }

        public String getModel()
        {
            return model;
        }

        public void setModel(String model)
        {
            this.model = model;
        }

        public String getDetail()
        {
            return detail;
        }

        public void setDetail(String detail)
        {
            this.detail = detail;
        }

        public long getDurationMillis()
        {
            return durationMillis;
        }

        public void setDurationMillis(long durationMillis)
        {
            this.durationMillis = durationMillis;
        }
    }
}
