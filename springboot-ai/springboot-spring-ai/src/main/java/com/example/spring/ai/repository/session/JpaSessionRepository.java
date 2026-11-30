package com.example.spring.ai.repository.session;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.TypeReference;
import com.example.spring.ai.entity.ConversationSessionEntity;
import com.example.spring.ai.entity.ConversationSessionEventEntity;
import com.example.spring.ai.repository.jpa.ConversationSessionEventJpaRepository;
import com.example.spring.ai.repository.jpa.ConversationSessionJpaRepository;
import jakarta.annotation.Resource;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.EventFilter;
import org.springframework.ai.session.EventType;
import org.springframework.ai.session.Session;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.SessionRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Spring AI 2.1 SessionRepository 的 JPA 实现。
 * 会话和事件都保存在 MySQL，事件按 eventIndex 追加，并通过版本号避免并发覆盖。
 */
@Repository
@Profile("persistent")
public class JpaSessionRepository implements SessionRepository
{
    @Resource
    private ConversationSessionJpaRepository sessionJpaRepository;

    @Resource
    private ConversationSessionEventJpaRepository eventJpaRepository;

    @Resource
    private TransactionTemplate transactionTemplate;

    @Override
    public Session save(Session session)
    {
        ConversationSessionEntity existing = sessionJpaRepository.findById(session.id()).orElse(null);
        if (existing == null)
        {
            ConversationSessionEntity saved = sessionJpaRepository.saveAndFlush(
                    toSessionEntity(session, 0L));
            return toSession(saved);
        }

        existing.setExpiresAt(session.expiresAt());
        existing.setMetadataJson(JSON.toJSONString(session.metadata()));
        return toSession(sessionJpaRepository.saveAndFlush(existing));
    }

    @Override
    public boolean saveIfAbsent(Session session)
    {
        try
        {
            Boolean inserted = transactionTemplate.execute(status -> {
                if (sessionJpaRepository.existsById(session.id()))
                {
                    return false;
                }
                sessionJpaRepository.saveAndFlush(toSessionEntity(session, 0L));
                return true;
            });
            return Boolean.TRUE.equals(inserted);
        }
        catch (DataIntegrityViolationException exception)
        {
            // 唯一主键是最终并发保护：另一个请求先插入时，本次创建直接让出。
            return false;
        }
    }

    @Override
    public Session findById(String sessionId)
    {
        ConversationSessionEntity entity = sessionJpaRepository.findById(sessionId).orElse(null);
        return entity == null ? null : toSession(entity);
    }

    @Override
    public List<Session> findByMetadata(String name, String value)
    {
        List<ConversationSessionEntity> entities = sessionJpaRepository.findAll();
        entities.sort(Comparator.comparing(ConversationSessionEntity::getCreatedAt)
                .thenComparing(ConversationSessionEntity::getId));
        List<Session> sessions = new ArrayList<Session>();
        for (ConversationSessionEntity entity : entities)
        {
            Map<String, Object> metadata = readMap(entity.getMetadataJson());
            if (metadata.containsKey(name) && value.equals(String.valueOf(metadata.get(name))))
            {
                sessions.add(toSession(entity));
            }
        }
        return sessions;
    }

    @Override
    @Transactional
    public void delete(String sessionId)
    {
        eventJpaRepository.deleteBySessionId(sessionId);
        sessionJpaRepository.deleteById(sessionId);
    }

    @Override
    @Transactional
    public int deleteExpiredSessions(Instant before)
    {
        List<ConversationSessionEntity> expired = sessionJpaRepository.findByExpiresAtBefore(before);
        for (ConversationSessionEntity entity : expired)
        {
            delete(entity.getId());
        }
        return expired.size();
    }

    @Override
    @Transactional
    public void appendEvent(SessionEvent event)
    {
        ConversationSessionEntity session = lockSession(event.getSessionId());
        ConversationSessionEventEntity existing = eventJpaRepository.findById(event.getId()).orElse(null);
        if (existing != null)
        {
            if (!existing.getSessionId().equals(event.getSessionId()))
            {
                throw new IllegalStateException("Event id is already used by another session: " + event.getId());
            }
            return;
        }

        long eventIndex = nextEventIndex(event.getSessionId());
        eventJpaRepository.saveAndFlush(toEventEntity(event, eventIndex));
        session.setVersion(session.getVersion() + 1);
        sessionJpaRepository.saveAndFlush(session);
    }

    @Override
    @Transactional
    public boolean appendEvents(String sessionId, List<SessionEvent> events, long expectedVersion)
    {
        if (events == null || events.isEmpty())
        {
            throw new IllegalArgumentException("events must not be empty");
        }

        Set<String> ids = new HashSet<String>();
        for (SessionEvent event : events)
        {
            if (!sessionId.equals(event.getSessionId()))
            {
                throw new IllegalArgumentException("Every event must belong to session " + sessionId);
            }
            if (!ids.add(event.getId()))
            {
                throw new IllegalArgumentException("Duplicate event id: " + event.getId());
            }
        }

        ConversationSessionEntity session = lockSession(sessionId);
        if (session.getVersion() != expectedVersion)
        {
            return false;
        }

        long eventIndex = nextEventIndex(sessionId);
        List<ConversationSessionEventEntity> entities = new ArrayList<ConversationSessionEventEntity>();
        for (SessionEvent event : events)
        {
            ConversationSessionEventEntity existing = eventJpaRepository.findById(event.getId()).orElse(null);
            if (existing != null)
            {
                if (!existing.getSessionId().equals(sessionId))
                {
                    throw new IllegalStateException("Event id is already used by another session: " + event.getId());
                }
                throw new IllegalArgumentException("Event id already exists: " + event.getId());
            }
            entities.add(toEventEntity(event, eventIndex));
            eventIndex++;
        }

        eventJpaRepository.saveAllAndFlush(entities);
        session.setVersion(session.getVersion() + 1);
        sessionJpaRepository.saveAndFlush(session);
        return true;
    }

    @Override
    public long getEventVersion(String sessionId)
    {
        ConversationSessionEntity session = sessionJpaRepository.findById(sessionId).orElse(null);
        return session == null ? 0L : session.getVersion();
    }

    @Override
    public List<SessionEvent> findEvents(String sessionId, EventFilter filter)
    {
        List<ConversationSessionEventEntity> entities = eventJpaRepository
                .findBySessionIdOrderByEventIndexAsc(sessionId);
        List<SessionEvent> events = new ArrayList<SessionEvent>();
        for (ConversationSessionEventEntity entity : entities)
        {
            events.add(toSessionEvent(entity));
        }
        return filter.apply(events);
    }

    private ConversationSessionEntity lockSession(String sessionId)
    {
        ConversationSessionEntity session = sessionJpaRepository.findByIdForUpdate(sessionId);
        if (session == null)
        {
            throw new IllegalArgumentException("Session not found: " + sessionId);
        }
        return session;
    }

    private long nextEventIndex(String sessionId)
    {
        ConversationSessionEventEntity last = eventJpaRepository
                .findFirstBySessionIdOrderByEventIndexDesc(sessionId);
        return last == null ? 0L : last.getEventIndex() + 1;
    }

    private ConversationSessionEntity toSessionEntity(Session session, long version)
    {
        return new ConversationSessionEntity(session.id(), session.createdAt(), session.expiresAt(),
                JSON.toJSONString(session.metadata()), version);
    }

    private Session toSession(ConversationSessionEntity entity)
    {
        return Session.builder()
                .id(entity.getId())
                .createdAt(entity.getCreatedAt())
                .expiresAt(entity.getExpiresAt())
                .metadata(readMap(entity.getMetadataJson()))
                .build();
    }

    private ConversationSessionEventEntity toEventEntity(SessionEvent event, long eventIndex)
    {
        Message message = event.hasMessage() ? event.getMessage() : null;
        String messageType = message == null ? null : message.getMessageType().name();
        String messageContent = message == null ? null : message.getText();
        String messageMetadataJson = message == null ? null : JSON.toJSONString(message.getMetadata());
        String toolDataJson = serializeToolData(message);
        String payloadJson = JSON.toJSONString(event.getPayload());
        String eventMetadataJson = JSON.toJSONString(event.getMetadata());
        return new ConversationSessionEventEntity(event.getId(), event.getSessionId(), eventIndex,
                event.getTimestamp(), event.getType().name(), messageType, messageContent,
                messageMetadataJson, toolDataJson, payloadJson, eventMetadataJson);
    }

    private SessionEvent toSessionEvent(ConversationSessionEventEntity entity)
    {
        EventType eventType = EventType.of(entity.getEventType());
        SessionEvent.Builder builder = SessionEvent.builder()
                .id(entity.getId())
                .sessionId(entity.getSessionId())
                .timestamp(entity.getTimestamp())
                .type(eventType)
                .payload(readMap(entity.getPayloadJson()))
                .metadata(readMap(entity.getEventMetadataJson()));
        if (entity.getMessageType() != null)
        {
            builder.message(toMessage(entity));
        }
        return builder.build();
    }

    private Message toMessage(ConversationSessionEventEntity entity)
    {
        MessageType messageType = MessageType.valueOf(entity.getMessageType());
        Map<String, Object> metadata = readMap(entity.getMessageMetadataJson());
        String content = entity.getMessageContent();
        if (messageType == MessageType.USER)
        {
            return UserMessage.builder().text(content).metadata(metadata).build();
        }
        if (messageType == MessageType.ASSISTANT)
        {
            List<AssistantMessage.ToolCall> toolCalls = entity.getToolDataJson() == null
                    ? List.of() : JSON.parseArray(entity.getToolDataJson(), AssistantMessage.ToolCall.class);
            return AssistantMessage.builder()
                    .content(content)
                    .properties(metadata)
                    .toolCalls(toolCalls)
                    .build();
        }
        if (messageType == MessageType.SYSTEM)
        {
            return SystemMessage.builder().text(content).metadata(metadata).build();
        }
        if (messageType == MessageType.TOOL)
        {
            List<ToolResponseMessage.ToolResponse> responses = entity.getToolDataJson() == null
                    ? List.of() : JSON.parseArray(entity.getToolDataJson(), ToolResponseMessage.ToolResponse.class);
            return ToolResponseMessage.builder().responses(responses).metadata(metadata).build();
        }
        throw new IllegalArgumentException("Unsupported message type: " + messageType);
    }

    private String serializeToolData(Message message)
    {
        if (message instanceof AssistantMessage)
        {
            AssistantMessage assistantMessage = (AssistantMessage) message;
            return assistantMessage.getToolCalls().isEmpty()
                    ? null : JSON.toJSONString(assistantMessage.getToolCalls());
        }
        if (message instanceof ToolResponseMessage)
        {
            ToolResponseMessage toolResponseMessage = (ToolResponseMessage) message;
            return toolResponseMessage.getResponses().isEmpty()
                    ? null : JSON.toJSONString(toolResponseMessage.getResponses());
        }
        return null;
    }

    private Map<String, Object> readMap(String json)
    {
        if (json == null || json.trim().isEmpty())
        {
            return Map.of();
        }
        return JSON.parseObject(json, new TypeReference<Map<String, Object>>()
        {
        });
    }
}
