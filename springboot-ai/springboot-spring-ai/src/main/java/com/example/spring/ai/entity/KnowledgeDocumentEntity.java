package com.example.spring.ai.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * 知识文档的 MySQL 持久化对象。
 * 摘要整体保存为 JSON 文本，避免把展示结构耦合到数据库列。
 */
@Entity
@Table(name = "ai_knowledge_document")
public class KnowledgeDocumentEntity
{
    @Id
    @Column(length = 36, nullable = false)
    private String id;

    @Column(length = 200, nullable = false)
    private String title;

    @Lob
    @Column(nullable = false)
    private String content;

    @Column(length = 500)
    private String source;

    @Lob
    @Column(name = "summary_json")
    private String summaryJson;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected KnowledgeDocumentEntity()
    {
    }

    public KnowledgeDocumentEntity(String id, String title, String content, String source,
            String summaryJson, LocalDateTime createdAt)
    {
        this.id = id;
        this.title = title;
        this.content = content;
        this.source = source;
        this.summaryJson = summaryJson;
        this.createdAt = createdAt;
    }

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

    public String getSummaryJson()
    {
        return summaryJson;
    }

    public void setSummaryJson(String summaryJson)
    {
        this.summaryJson = summaryJson;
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
