package com.example.spring.ai.repository;

import com.example.spring.ai.model.bo.KnowledgeChunk;
import com.example.spring.ai.model.bo.KnowledgeDocument;
import com.example.spring.ai.model.vo.KnowledgeSummary;

import java.util.List;
import java.util.Optional;

/**
 * 知识文档仓储。
 * 第 2 阶段使用内存实现，第 4 阶段使用 JPA 实现，业务服务不依赖具体存储。
 */
public interface KnowledgeDocumentRepository
{
    void save(KnowledgeDocument document, List<KnowledgeChunk> chunks);

    Optional<KnowledgeDocument> findById(String documentId);

    List<KnowledgeDocument> findAll();

    List<KnowledgeChunk> findChunksByDocumentId(String documentId);

    List<KnowledgeChunk> findAllChunks();

    void updateSummary(String documentId, KnowledgeSummary summary);
}
