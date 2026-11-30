package com.example.spring.ai.model.vo;

/**
 * JSON Schema 结构化输出兼容性探测结果。
 */
public class StructuredOutputCheckResult
{
    private boolean supported;
    private KnowledgeSummary summary;
    private String message;
    private long durationMillis;

    public boolean isSupported()
    {
        return supported;
    }

    public void setSupported(boolean supported)
    {
        this.supported = supported;
    }

    public KnowledgeSummary getSummary()
    {
        return summary;
    }

    public void setSummary(KnowledgeSummary summary)
    {
        this.summary = summary;
    }

    public String getMessage()
    {
        return message;
    }

    public void setMessage(String message)
    {
        this.message = message;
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
