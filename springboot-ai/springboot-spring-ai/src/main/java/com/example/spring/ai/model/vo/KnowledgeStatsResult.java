package com.example.spring.ai.model.vo;

/**
 * 知识库状态，用于确认文档、片段和向量数量是否一致。
 */
public class KnowledgeStatsResult
{
    private int documentCount;
    private int chunkCount;
    private int vectorCount;

    public int getDocumentCount()
    {
        return documentCount;
    }

    public void setDocumentCount(int documentCount)
    {
        this.documentCount = documentCount;
    }

    public int getChunkCount()
    {
        return chunkCount;
    }

    public void setChunkCount(int chunkCount)
    {
        this.chunkCount = chunkCount;
    }

    public int getVectorCount()
    {
        return vectorCount;
    }

    public void setVectorCount(int vectorCount)
    {
        this.vectorCount = vectorCount;
    }
}
