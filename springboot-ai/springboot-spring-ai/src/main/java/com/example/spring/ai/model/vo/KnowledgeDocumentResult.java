package com.example.spring.ai.model.vo;

import java.time.LocalDateTime;

/**
 * 知识文档入库结果。
 */
public class KnowledgeDocumentResult
{
    private String documentId;
    private String title;
    private String source;
    private int chunkCount;
    private LocalDateTime createdAt;

    public String getDocumentId()
    {
        return documentId;
    }

    public void setDocumentId(String documentId)
    {
        this.documentId = documentId;
    }

    public String getTitle()
    {
        return title;
    }

    public void setTitle(String title)
    {
        this.title = title;
    }

    public String getSource()
    {
        return source;
    }

    public void setSource(String source)
    {
        this.source = source;
    }

    public int getChunkCount()
    {
        return chunkCount;
    }

    public void setChunkCount(int chunkCount)
    {
        this.chunkCount = chunkCount;
    }

    public LocalDateTime getCreatedAt()
    {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt)
    {
        this.createdAt = createdAt;
    }
}
