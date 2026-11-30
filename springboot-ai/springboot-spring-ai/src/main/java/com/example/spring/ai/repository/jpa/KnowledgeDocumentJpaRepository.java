package com.example.spring.ai.repository.jpa;

import com.example.spring.ai.entity.KnowledgeDocumentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KnowledgeDocumentJpaRepository extends JpaRepository<KnowledgeDocumentEntity, String>
{
}
