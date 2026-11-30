package com.example.spring.ai.model.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 知识检索结果。
 */
public class KnowledgeSearchResult
{
    private String query;
    private List<KnowledgeHit> hits = new ArrayList<KnowledgeHit>();
    private long durationMillis;

    public String getQuery()
    {
        return query;
    }

    public void setQuery(String query)
    {
        this.query = query;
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
