package com.example.spring.ai.model.bo;

/**
 * 知识文档切分后的一个检索片段。
 * id 使用“文档 ID + 片段序号”，持久化重建向量时可用于幂等写入。
 */
public class KnowledgeChunk
{
    private String id;
    private String documentId;
    private int chunkIndex;
    private String content;

    public String getId()
    {
        return id;
    }

    public void setId(String id)
    {
        this.id = id;
    }

    public String getDocumentId()
    {
        return documentId;
    }

    public void setDocumentId(String documentId)
    {
        this.documentId = documentId;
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
}
