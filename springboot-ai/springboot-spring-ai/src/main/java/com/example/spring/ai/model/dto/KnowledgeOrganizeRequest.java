package com.example.spring.ai.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 对已入库文档执行知识整理的请求参数。
 */
public class KnowledgeOrganizeRequest
{
    @NotBlank(message = "documentId 不能为空")
    @Size(max = 100, message = "documentId 最多 100 个字符")
    private String documentId;

    public String getDocumentId()
    {
        return documentId;
    }

    public void setDocumentId(String documentId)
    {
        this.documentId = documentId;
    }
}
