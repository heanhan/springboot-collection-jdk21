package com.example.spring.ai.model.vo;

/**
 * 一条知识检索命中结果。
 */
public class KnowledgeHit
{
    private String documentId;
    private String title;
    private int chunkIndex;
    private String content;
    private double score;

    public String getDocumentId()
    {
        return documentId;
    }

    public void setDocumentId(String documentId)
    {
        this.documentId = documentId;
    }

    public String getTitle()
    {
        return title;
    }

    public void setTitle(String title)
    {
        this.title = title;
    }

    public int getChunkIndex()
    {
        return chunkIndex;
    }

    public void setChunkIndex(int chunkIndex)
    {
        this.chunkIndex = chunkIndex;
    }

    public String getContent()
    {
        return content;
    }

    public void setContent(String content)
    {
        this.content = content;
    }

    public double getScore()
    {
        return score;
    }

    public void setScore(double score)
    {
        this.score = score;
    }
}
