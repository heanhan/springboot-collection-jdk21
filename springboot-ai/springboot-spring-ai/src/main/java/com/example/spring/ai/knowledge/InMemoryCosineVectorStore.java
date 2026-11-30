package com.example.spring.ai.knowledge;

import com.example.spring.ai.model.bo.KnowledgeChunk;
import com.example.spring.ai.model.vo.KnowledgeHit;
import jakarta.annotation.Resource;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 内存向量存储：显式计算余弦相似度，帮助理解 RAG 的检索原理。
 * 生产或大数据量场景应使用 SimpleVectorStore、PgVectorStore 等专用实现。
 */
@Component
@Profile("memory")
public class InMemoryCosineVectorStore implements KnowledgeVectorStore
{
    @Resource
    private EmbeddingModel embeddingModel;

    private final Map<String, StoredVector> vectors = new ConcurrentHashMap<String, StoredVector>();

    @Override
    public void add(List<KnowledgeChunk> chunks)
    {
        if (chunks == null || chunks.isEmpty())
        {
            return;
        }

        List<String> texts = new ArrayList<String>();
        for (KnowledgeChunk chunk : chunks)
        {
            texts.add(chunk.getContent());
        }
        EmbeddingResponse response = embeddingModel.embedForResponse(texts);
        if (response == null || response.getResults() == null
                || response.getResults().size() != chunks.size())
        {
            throw new IllegalStateException("Embedding 返回数量与知识片段数量不一致");
        }

        for (int index = 0; index < chunks.size(); index++)
        {
            KnowledgeChunk chunk = chunks.get(index);
            Embedding embedding = response.getResults().get(index);
            StoredVector storedVector = new StoredVector();
            storedVector.chunk = chunk;
            storedVector.embedding = embedding.getOutput();
            vectors.put(chunk.getId(), storedVector);
        }
    }

    @Override
    public List<KnowledgeHit> search(String query, int topK)
    {
        float[] queryEmbedding = embeddingModel.embed(query);
        List<ScoredVector> scoredVectors = new ArrayList<ScoredVector>();
        for (StoredVector storedVector : vectors.values())
        {
            double score = cosineSimilarity(queryEmbedding, storedVector.embedding);
            scoredVectors.add(new ScoredVector(storedVector.chunk, score));
        }
        scoredVectors.sort(new Comparator<ScoredVector>()
        {
            @Override
            public int compare(ScoredVector left, ScoredVector right)
            {
                return Double.compare(right.score, left.score);
            }
        });

        List<KnowledgeHit> hits = new ArrayList<KnowledgeHit>();
        int limit = Math.min(topK, scoredVectors.size());
        for (int index = 0; index < limit; index++)
        {
            ScoredVector scoredVector = scoredVectors.get(index);
            KnowledgeHit hit = new KnowledgeHit();
            hit.setDocumentId(scoredVector.chunk.getDocumentId());
            hit.setChunkIndex(scoredVector.chunk.getChunkIndex());
            hit.setContent(scoredVector.chunk.getContent());
            hit.setScore(scoredVector.score);
            hits.add(hit);
        }
        return hits;
    }

    @Override
    public int size()
    {
        return vectors.size();
    }

    private double cosineSimilarity(float[] left, float[] right)
    {
        if (left == null || right == null || left.length != right.length || left.length == 0)
        {
            return 0.0;
        }
        double dotProduct = 0.0;
        double leftNorm = 0.0;
        double rightNorm = 0.0;
        for (int index = 0; index < left.length; index++)
        {
            dotProduct += left[index] * right[index];
            leftNorm += left[index] * left[index];
            rightNorm += right[index] * right[index];
        }
        if (leftNorm == 0.0 || rightNorm == 0.0)
        {
            return 0.0;
        }
        return dotProduct / (Math.sqrt(leftNorm) * Math.sqrt(rightNorm));
    }

    private static class StoredVector
    {
        private KnowledgeChunk chunk;
        private float[] embedding;
    }

    private static class ScoredVector
    {
        private final KnowledgeChunk chunk;
        private final double score;

        private ScoredVector(KnowledgeChunk chunk, double score)
        {
            this.chunk = chunk;
            this.score = score;
        }
    }
}
