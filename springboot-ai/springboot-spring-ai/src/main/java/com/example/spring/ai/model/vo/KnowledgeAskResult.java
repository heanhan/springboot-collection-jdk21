package com.example.spring.ai.model.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 知识库问答结果，同时返回答案和参考片段，便于观察 RAG 的检索来源。
 */
public class KnowledgeAskResult
{
    private String answer;
    private String model;
    private String conversationId;
    private List<KnowledgeHit> hits = new ArrayList<KnowledgeHit>();
    private long durationMillis;

    public String getAnswer()
    {
        return answer;
    }

    public void setAnswer(String answer)
    {
        this.answer = answer;
    }

    public String getModel()
    {
        return model;
    }

    public void setModel(String model)
    {
        this.model = model;
    }

    public String getConversationId()
    {
        return conversationId;
    }

    public void setConversationId(String conversationId)
    {
        this.conversationId = conversationId;
    }

    public List<KnowledgeHit> getHits()
    {
        return hits;
    }

    public void setHits(List<KnowledgeHit> hits)
    {
        this.hits = hits;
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
