package com.example.spring.ai.model.vo;

import java.util.List;

/**
 * Tool Calling 兼容性探测结果。
 * supported 只有在模型确实发起工具调用、工具确实执行后才为 true。
 */
public class ToolCallingCheckResult
{
    private boolean supported;
    private int invocationCount;
    private List<String> topics;
    private String answer;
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

    public int getInvocationCount()
    {
        return invocationCount;
    }

    public void setInvocationCount(int invocationCount)
    {
        this.invocationCount = invocationCount;
    }

    public List<String> getTopics()
    {
        return topics;
    }

    public void setTopics(List<String> topics)
    {
        this.topics = topics;
    }

    public String getAnswer()
    {
        return answer;
    }

    public void setAnswer(String answer)
    {
        this.answer = answer;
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
