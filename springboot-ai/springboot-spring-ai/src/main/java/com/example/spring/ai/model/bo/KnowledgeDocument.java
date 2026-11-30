package com.example.spring.ai.model.bo;

import com.example.spring.ai.model.vo.KnowledgeSummary;

import java.time.LocalDateTime;

/**
 * 知识库中的一篇原始文档。
 * 文档正文和检索片段分开保存，便于理解 RAG 的数据准备过程。
 */
public class KnowledgeDocument
{
    private String id;
    private String title;
    private String content;
    private String source;
    private KnowledgeSummary summary;
    private LocalDateTime createdAt;

    public String getId()
    {
        return id;
    }

    public void setId(String id)
    {
        this.id = id;
    }

    public String getTitle()
    {
        return title;
    }

    public void setTitle(String title)
    {
        this.title = title;
    }

    public String getContent()
    {
        return content;
    }

    public void setContent(String content)
    {
        this.content = content;
    }

    public String getSource()
    {
        return source;
    }

    public void setSource(String source)
    {
        this.source = source;
    }

    public KnowledgeSummary getSummary()
    {
        return summary;
    }

    public void setSummary(KnowledgeSummary summary)
    {
        this.summary = summary;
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
