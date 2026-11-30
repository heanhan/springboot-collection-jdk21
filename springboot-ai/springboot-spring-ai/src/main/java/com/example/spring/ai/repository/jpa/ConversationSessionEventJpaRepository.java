package com.example.spring.ai.repository.jpa;

import com.example.spring.ai.entity.ConversationSessionEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConversationSessionEventJpaRepository
        extends JpaRepository<ConversationSessionEventEntity, String>
{
    List<ConversationSessionEventEntity> findBySessionIdOrderByEventIndexAsc(String sessionId);

    ConversationSessionEventEntity findFirstBySessionIdOrderByEventIndexDesc(String sessionId);

    void deleteBySessionId(String sessionId);
}
