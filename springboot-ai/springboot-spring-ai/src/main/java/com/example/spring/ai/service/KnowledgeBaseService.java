package com.example.spring.ai.service;

import com.example.spring.ai.exception.AIServiceException;
import com.example.spring.ai.model.bo.KnowledgeChunk;
import com.example.spring.ai.model.bo.KnowledgeDocument;
import com.example.spring.ai.model.dto.KnowledgeDocumentRequest;
import com.example.spring.ai.model.dto.KnowledgeSearchRequest;
import com.example.spring.ai.model.vo.KnowledgeDocumentResult;
import com.example.spring.ai.model.vo.KnowledgeHit;
import com.example.spring.ai.model.vo.KnowledgeSearchResult;
import com.example.spring.ai.model.vo.KnowledgeStatsResult;
import com.example.spring.ai.knowledge.KnowledgeVectorStore;
import com.example.spring.ai.knowledge.TextChunker;
import com.example.spring.ai.repository.KnowledgeDocumentRepository;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 知识库基础服务：文档入库、切分、向量写入和相似度检索。
 */
@Service
public class KnowledgeBaseService
{
    private static final Logger log = LoggerFactory.getLogger(KnowledgeBaseService.class);

    @Resource
    private KnowledgeDocumentRepository documentRepository;

    @Resource
    private KnowledgeVectorStore vectorStore;

    @Resource
    private TextChunker textChunker;

    public KnowledgeDocumentResult addDocument(KnowledgeDocumentRequest request)
    {
        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(UUID.randomUUID().toString());
        document.setTitle(request.getTitle().trim());
        document.setContent(request.getContent().trim());
        document.setSource(request.getSource() == null ? "" : request.getSource().trim());
        document.setCreatedAt(LocalDateTime.now());

        List<KnowledgeChunk> chunks = textChunker.split(document);
        documentRepository.save(document, chunks);
        try
        {
            vectorStore.add(chunks);
        }
        catch (RuntimeException exception)
        {
            log.error("知识向量写入失败，异常类型={}", exception.getClass().getName());
            throw new AIServiceException("知识向量写入失败，请检查 Embedding 模型和向量存储");
        }

        KnowledgeDocumentResult result = new KnowledgeDocumentResult();
        result.setDocumentId(document.getId());
        result.setTitle(document.getTitle());
        result.setSource(document.getSource());
        result.setChunkCount(chunks.size());
        result.setCreatedAt(document.getCreatedAt());
        return result;
    }

    public List<KnowledgeDocument> listDocuments()
    {
        return documentRepository.findAll();
    }

    public KnowledgeDocument getDocument(String documentId)
    {
        return documentRepository.findById(documentId)
                .orElseThrow(() -> new AIServiceException(org.springframework.http.HttpStatus.NOT_FOUND,
                        "知识文档不存在"));
    }

    public KnowledgeStatsResult stats()
    {
        KnowledgeStatsResult result = new KnowledgeStatsResult();
        result.setDocumentCount(documentRepository.findAll().size());
        result.setChunkCount(documentRepository.findAllChunks().size());
        result.setVectorCount(vectorStore.size());
        return result;
    }

    public KnowledgeSearchResult search(KnowledgeSearchRequest request)
    {
        KnowledgeSearchResult result = new KnowledgeSearchResult();
        result.setQuery(request.getQuery());
        int topK = request.getTopK() == null ? 5 : request.getTopK();
        long startTime = System.currentTimeMillis();
        try
        {
            List<KnowledgeHit> hits = vectorStore.search(request.getQuery(), topK);
            for (KnowledgeHit hit : hits)
            {
                documentRepository.findById(hit.getDocumentId())
                        .ifPresent(document -> hit.setTitle(document.getTitle()));
            }
            result.setHits(hits);
        }
        catch (RuntimeException exception)
        {
            log.error("知识检索失败，异常类型={}", exception.getClass().getName());
            throw new AIServiceException("知识检索失败，请检查 Embedding 模型和向量存储");
        }
        result.setDurationMillis(System.currentTimeMillis() - startTime);
        return result;
    }
}
