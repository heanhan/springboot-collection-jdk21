package com.example.spring.ai.repository.jpa;

import com.example.spring.ai.entity.ConversationSessionEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface ConversationSessionJpaRepository extends JpaRepository<ConversationSessionEntity, String>
{
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select session from ConversationSessionEntity session where session.id = :id")
    ConversationSessionEntity findByIdForUpdate(@Param("id") String id);

    List<ConversationSessionEntity> findByExpiresAtBefore(Instant expiresAt);
}
