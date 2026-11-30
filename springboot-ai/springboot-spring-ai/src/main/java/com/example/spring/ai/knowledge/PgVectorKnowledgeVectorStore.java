package com.example.spring.ai.knowledge;

import com.example.spring.ai.config.PersistenceProperties;
import com.example.spring.ai.model.bo.KnowledgeChunk;
import com.example.spring.ai.model.vo.KnowledgeHit;
import jakarta.annotation.Resource;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 基于 Spring AI PgVectorStore 的向量检索实现。
 * 文档片段仍以 MySQL 为业务事实来源，PostgreSQL 只负责向量和相似度计算。
 */
@Component
@Profile("persistent")
public class PgVectorKnowledgeVectorStore implements KnowledgeVectorStore
{
    @Resource
    private PgVectorStore pgVectorStore;

    @Resource(name = "pgVectorJdbcTemplate")
    private JdbcTemplate pgVectorJdbcTemplate;

    @Resource
    private PersistenceProperties persistenceProperties;

    @Override
    public void add(List<KnowledgeChunk> chunks)
    {
        if (chunks == null || chunks.isEmpty())
        {
            return;
        }
        List<Document> documents = new ArrayList<Document>();
        for (KnowledgeChunk chunk : chunks)
        {
            documents.add(Document.builder()
                    .id(chunk.getId())
                    .text(chunk.getContent())
                    .metadata("documentId", chunk.getDocumentId())
                    .metadata("chunkIndex", chunk.getChunkIndex())
                    .build());
        }
        pgVectorStore.add(documents);
    }

    @Override
    public List<KnowledgeHit> search(String query, int topK)
    {
        SearchRequest request = SearchRequest.builder()
                .query(query)
                .topK(topK)
                .similarityThreshold(0.0)
                .build();
        List<Document> documents = pgVectorStore.similaritySearch(request);
        List<KnowledgeHit> hits = new ArrayList<KnowledgeHit>();
        for (Document document : documents)
        {
            KnowledgeHit hit = new KnowledgeHit();
            hit.setDocumentId(String.valueOf(document.getMetadata().get("documentId")));
            hit.setChunkIndex(Integer.parseInt(String.valueOf(document.getMetadata().get("chunkIndex"))));
            hit.setContent(document.getText());
            hit.setScore(document.getScore() == null ? 0.0 : document.getScore());
            hits.add(hit);
        }
        return hits;
    }

    @Override
    public int size()
    {
        String tableName = persistenceProperties.getPgvector().getTableName();
        Integer count = pgVectorJdbcTemplate.queryForObject("SELECT COUNT(*) FROM public." + tableName, Integer.class);
        return count == null ? 0 : count;
    }
}
