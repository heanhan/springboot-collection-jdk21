package com.example.spring.ai.knowledge;

import com.example.spring.ai.model.bo.KnowledgeChunk;
import com.example.spring.ai.model.vo.KnowledgeHit;

import java.util.List;

/**
 * 知识向量存储的统一入口。
 * 业务层只关心“写入片段”和“相似度检索”，不关注 SimpleVectorStore 或 PgVectorStore。
 */
public interface KnowledgeVectorStore
{
    void add(List<KnowledgeChunk> chunks);

    List<KnowledgeHit> search(String query, int topK);

    int size();
}
