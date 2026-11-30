package com.example.spring.ai.repository;

import com.alibaba.fastjson2.JSON;
import com.example.spring.ai.entity.KnowledgeChunkEntity;
import com.example.spring.ai.entity.KnowledgeDocumentEntity;
import com.example.spring.ai.exception.AIServiceException;
import com.example.spring.ai.model.bo.KnowledgeChunk;
import com.example.spring.ai.model.bo.KnowledgeDocument;
import com.example.spring.ai.model.vo.KnowledgeSummary;
import com.example.spring.ai.repository.jpa.KnowledgeChunkJpaRepository;
import com.example.spring.ai.repository.jpa.KnowledgeDocumentJpaRepository;
import jakarta.annotation.Resource;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * 知识库的 JPA 持久化实现。
 * MySQL 只保存文档、片段和结构化摘要，向量统一交给 PostgreSQL。
 */
@Repository
@Profile("persistent")
public class JpaKnowledgeDocumentRepository implements KnowledgeDocumentRepository
{
    @Resource
    private KnowledgeDocumentJpaRepository documentJpaRepository;

    @Resource
    private KnowledgeChunkJpaRepository chunkJpaRepository;

    @Override
    @Transactional
    public void save(KnowledgeDocument document, List<KnowledgeChunk> chunks)
    {
        String summaryJson = document.getSummary() == null
                ? null : JSON.toJSONString(document.getSummary());
        KnowledgeDocumentEntity entity = new KnowledgeDocumentEntity(document.getId(), document.getTitle(),
                document.getContent(), document.getSource(), summaryJson, document.getCreatedAt());
        documentJpaRepository.saveAndFlush(entity);

        List<KnowledgeChunkEntity> chunkEntities = new ArrayList<KnowledgeChunkEntity>();
        for (KnowledgeChunk chunk : chunks)
        {
            chunkEntities.add(new KnowledgeChunkEntity(chunk.getId(), chunk.getDocumentId(),
                    chunk.getChunkIndex(), chunk.getContent()));
        }
        chunkJpaRepository.saveAll(chunkEntities);
    }

    @Override
    public Optional<KnowledgeDocument> findById(String documentId)
    {
        return documentJpaRepository.findById(documentId).map(this::toBusinessObject);
    }

    @Override
    public List<KnowledgeDocument> findAll()
    {
        List<KnowledgeDocument> documents = new ArrayList<KnowledgeDocument>();
        for (KnowledgeDocumentEntity entity : documentJpaRepository.findAll())
        {
            documents.add(toBusinessObject(entity));
        }
        documents.sort(new Comparator<KnowledgeDocument>()
        {
            @Override
            public int compare(KnowledgeDocument left, KnowledgeDocument right)
            {
                return right.getCreatedAt().compareTo(left.getCreatedAt());
            }
        });
        return documents;
    }

    @Override
    public List<KnowledgeChunk> findChunksByDocumentId(String documentId)
    {
        return toChunks(chunkJpaRepository.findByDocumentIdOrderByChunkIndexAsc(documentId));
    }

    @Override
    public List<KnowledgeChunk> findAllChunks()
    {
        return toChunks(chunkJpaRepository.findAll());
    }

    @Override
    @Transactional
    public void updateSummary(String documentId, KnowledgeSummary summary)
    {
        KnowledgeDocumentEntity entity = documentJpaRepository.findById(documentId)
                .orElseThrow(() -> new AIServiceException(HttpStatus.NOT_FOUND, "知识文档不存在"));
        entity.setSummaryJson(JSON.toJSONString(summary));
        documentJpaRepository.save(entity);
    }

    private KnowledgeDocument toBusinessObject(KnowledgeDocumentEntity entity)
    {
        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(entity.getId());
        document.setTitle(entity.getTitle());
        document.setContent(entity.getContent());
        document.setSource(entity.getSource());
        document.setCreatedAt(entity.getCreatedAt());
        if (entity.getSummaryJson() != null && !entity.getSummaryJson().trim().isEmpty())
        {
            document.setSummary(JSON.parseObject(entity.getSummaryJson(), KnowledgeSummary.class));
        }
        return document;
    }

    private List<KnowledgeChunk> toChunks(List<KnowledgeChunkEntity> entities)
    {
        List<KnowledgeChunk> chunks = new ArrayList<KnowledgeChunk>();
        for (KnowledgeChunkEntity entity : entities)
        {
            KnowledgeChunk chunk = new KnowledgeChunk();
            chunk.setId(entity.getId());
            chunk.setDocumentId(entity.getDocumentId());
            chunk.setChunkIndex(entity.getChunkIndex());
            chunk.setContent(entity.getContent());
            chunks.add(chunk);
        }
        return chunks;
    }
}
