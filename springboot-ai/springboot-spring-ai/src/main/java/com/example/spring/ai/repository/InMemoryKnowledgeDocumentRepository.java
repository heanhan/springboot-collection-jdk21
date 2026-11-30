package com.example.spring.ai.repository;

import com.example.spring.ai.model.bo.KnowledgeChunk;
import com.example.spring.ai.model.bo.KnowledgeDocument;
import com.example.spring.ai.model.vo.KnowledgeSummary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 学习阶段使用的内存知识库。
 * 应用重启后数据会丢失，第 4 阶段会替换为 JPA 持久化实现。
 */
@Repository
@Profile("memory")
public class InMemoryKnowledgeDocumentRepository implements KnowledgeDocumentRepository
{
    private final Map<String, KnowledgeDocument> documents = new ConcurrentHashMap<String, KnowledgeDocument>();
    private final Map<String, KnowledgeChunk> chunks = new ConcurrentHashMap<String, KnowledgeChunk>();

    @Override
    public void save(KnowledgeDocument document, List<KnowledgeChunk> chunkList)
    {
        documents.put(document.getId(), document);
        for (KnowledgeChunk chunk : chunkList)
        {
            chunks.put(chunk.getId(), chunk);
        }
    }

    @Override
    public Optional<KnowledgeDocument> findById(String documentId)
    {
        return Optional.ofNullable(documents.get(documentId));
    }

    @Override
    public List<KnowledgeDocument> findAll()
    {
        List<KnowledgeDocument> result = new ArrayList<KnowledgeDocument>(documents.values());
        result.sort(new Comparator<KnowledgeDocument>()
        {
            @Override
            public int compare(KnowledgeDocument left, KnowledgeDocument right)
            {
                return right.getCreatedAt().compareTo(left.getCreatedAt());
            }
        });
        return result;
    }

    @Override
    public List<KnowledgeChunk> findChunksByDocumentId(String documentId)
    {
        List<KnowledgeChunk> result = new ArrayList<KnowledgeChunk>();
        for (KnowledgeChunk chunk : chunks.values())
        {
            if (documentId.equals(chunk.getDocumentId()))
            {
                result.add(chunk);
            }
        }
        result.sort(new Comparator<KnowledgeChunk>()
        {
            @Override
            public int compare(KnowledgeChunk left, KnowledgeChunk right)
            {
                return Integer.compare(left.getChunkIndex(), right.getChunkIndex());
            }
        });
        return result;
    }

    @Override
    public List<KnowledgeChunk> findAllChunks()
    {
        return new ArrayList<KnowledgeChunk>(chunks.values());
    }

    @Override
    public void updateSummary(String documentId, KnowledgeSummary summary)
    {
        KnowledgeDocument document = documents.get(documentId);
        if (document != null)
        {
            document.setSummary(summary);
        }
    }
}
