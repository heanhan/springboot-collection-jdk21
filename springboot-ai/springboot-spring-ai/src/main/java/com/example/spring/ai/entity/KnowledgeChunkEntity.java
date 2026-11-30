package com.example.spring.ai.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * 知识片段的 MySQL 持久化对象。
 * documentId + chunkIndex 唯一，保证同一文档不会重复写入同一片段。
 */
@Entity
@Table(name = "ai_knowledge_chunk", uniqueConstraints = @UniqueConstraint(name = "uk_document_chunk",
        columnNames = { "documentId", "chunkIndex" }))
public class KnowledgeChunkEntity
{
    @Id
    @Column(length = 64, nullable = false)
    private String id;

    @Column(name = "document_id", length = 36, nullable = false)
    private String documentId;

    @Column(name = "chunk_index", nullable = false)
    private int chunkIndex;

    @Lob
    @Column(nullable = false)
    private String content;

    protected KnowledgeChunkEntity()
    {
    }

    public KnowledgeChunkEntity(String id, String documentId, int chunkIndex, String content)
    {
        this.id = id;
        this.documentId = documentId;
        this.chunkIndex = chunkIndex;
        this.content = content;
    }

    public String getId()
    {
        return id;
    }

    public void setId(String id)
    {
        this.id = id;
    }

    public String getDocumentId()
    {
        return documentId;
    }

    public void setDocumentId(String documentId)
    {
        this.documentId = documentId;
    }

    public int getChunkIndex()
    {
        return chunkIndex;
    }

    public void setChunkIndex(int chunkIndex)
    {
        this.chunkIndex = chunkIndex;
    }

    public String getContent()
    {
        return content;
    }

    public void setContent(String content)
    {
        this.content = content;
    }
}
