package com.example.spring.ai.model.vo;

/**
 * 知识整理结果。
 */
public class KnowledgeOrganizationResult
{
    private String documentId;
    private KnowledgeSummary summary;
    private long durationMillis;

    public String getDocumentId()
    {
        return documentId;
    }

    public void setDocumentId(String documentId)
    {
        this.documentId = documentId;
    }

    public KnowledgeSummary getSummary()
    {
        return summary;
    }

    public void setSummary(KnowledgeSummary summary)
    {
        this.summary = summary;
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
