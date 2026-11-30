package com.example.spring.ai.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * 追加式会话事件。
 * eventIndex 显式记录插入顺序，避免依赖时间戳排序。
 */
@Entity
@Table(name = "ai_conversation_event", uniqueConstraints = @UniqueConstraint(name = "uk_session_event_index",
        columnNames = { "sessionId", "eventIndex" }), indexes = @Index(name = "idx_session_event",
        columnList = "sessionId,eventIndex"))
public class ConversationSessionEventEntity
{
    @Id
    @Column(length = 36, nullable = false)
    private String id;

    @Column(name = "session_id", length = 100, nullable = false)
    private String sessionId;

    @Column(name = "event_index", nullable = false)
    private long eventIndex;

    @Column(nullable = false)
    private Instant timestamp;

    @Column(name = "event_type", length = 32, nullable = false)
    private String eventType;

    @Column(name = "message_type", length = 32)
    private String messageType;

    @Lob
    @Column(name = "message_content")
    private String messageContent;

    @Lob
    @Column(name = "message_metadata_json")
    private String messageMetadataJson;

    @Lob
    @Column(name = "tool_data_json")
    private String toolDataJson;

    @Lob
    @Column(name = "payload_json", nullable = false)
    private String payloadJson;

    @Lob
    @Column(name = "event_metadata_json", nullable = false)
    private String eventMetadataJson;

    protected ConversationSessionEventEntity()
    {
    }

    public ConversationSessionEventEntity(String id, String sessionId, long eventIndex, Instant timestamp,
            String eventType, String messageType, String messageContent, String messageMetadataJson,
            String toolDataJson, String payloadJson, String eventMetadataJson)
    {
        this.id = id;
        this.sessionId = sessionId;
        this.eventIndex = eventIndex;
        this.timestamp = timestamp;
        this.eventType = eventType;
        this.messageType = messageType;
        this.messageContent = messageContent;
        this.messageMetadataJson = messageMetadataJson;
        this.toolDataJson = toolDataJson;
        this.payloadJson = payloadJson;
        this.eventMetadataJson = eventMetadataJson;
    }

    public String getId()
    {
        return id;
    }

    public void setId(String id)
    {
        this.id = id;
    }

    public String getSessionId()
    {
        return sessionId;
    }

    public void setSessionId(String sessionId)
    {
        this.sessionId = sessionId;
    }

    public long getEventIndex()
    {
        return eventIndex;
    }

    public void setEventIndex(long eventIndex)
    {
        this.eventIndex = eventIndex;
    }

    public Instant getTimestamp()
    {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp)
    {
        this.timestamp = timestamp;
    }

    public String getEventType()
    {
        return eventType;
    }

    public void setEventType(String eventType)
    {
        this.eventType = eventType;
    }

    public String getMessageType()
    {
        return messageType;
    }

    public void setMessageType(String messageType)
    {
        this.messageType = messageType;
    }

    public String getMessageContent()
    {
        return messageContent;
    }

    public void setMessageContent(String messageContent)
    {
        this.messageContent = messageContent;
    }

    public String getMessageMetadataJson()
    {
        return messageMetadataJson;
    }

    public void setMessageMetadataJson(String messageMetadataJson)
    {
        this.messageMetadataJson = messageMetadataJson;
    }

    public String getToolDataJson()
    {
        return toolDataJson;
    }

    public void setToolDataJson(String toolDataJson)
    {
        this.toolDataJson = toolDataJson;
    }

    public String getPayloadJson()
    {
        return payloadJson;
    }

    public void setPayloadJson(String payloadJson)
    {
        this.payloadJson = payloadJson;
    }

    public String getEventMetadataJson()
    {
        return eventMetadataJson;
    }

    public void setEventMetadataJson(String eventMetadataJson)
    {
        this.eventMetadataJson = eventMetadataJson;
    }
}
