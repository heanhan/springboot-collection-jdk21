package com.example.spring.ai.repository.jpa;

import com.example.spring.ai.entity.KnowledgeChunkEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface KnowledgeChunkJpaRepository extends JpaRepository<KnowledgeChunkEntity, String>
{
    List<KnowledgeChunkEntity> findByDocumentIdOrderByChunkIndexAsc(String documentId);

    void deleteByDocumentId(String documentId);
}
