package com.example.spring.ai.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * 会话元数据。
 * version 对应 Spring AI Session 的事件版本，用于并发追加时的版本校验。
 */
@Entity
@Table(name = "ai_conversation_session")
public class ConversationSessionEntity
{
    @Id
    @Column(length = 100, nullable = false)
    private String id;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Lob
    @Column(name = "metadata_json", nullable = false)
    private String metadataJson;

    @Column(nullable = false)
    private long version;

    protected ConversationSessionEntity()
    {
    }

    public ConversationSessionEntity(String id, Instant createdAt, Instant expiresAt,
            String metadataJson, long version)
    {
        this.id = id;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.metadataJson = metadataJson;
        this.version = version;
    }

    public String getId()
    {
        return id;
    }

    public void setId(String id)
    {
        this.id = id;
    }

    public Instant getCreatedAt()
    {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt)
    {
        this.createdAt = createdAt;
    }

    public Instant getExpiresAt()
    {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt)
    {
        this.expiresAt = expiresAt;
    }

    public String getMetadataJson()
    {
        return metadataJson;
    }

    public void setMetadataJson(String metadataJson)
    {
        this.metadataJson = metadataJson;
    }

    public long getVersion()
    {
        return version;
    }

    public void setVersion(long version)
    {
        this.version = version;
    }
}
