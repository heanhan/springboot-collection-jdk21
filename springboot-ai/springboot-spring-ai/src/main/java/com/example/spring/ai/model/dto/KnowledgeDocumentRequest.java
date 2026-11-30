package com.example.spring.ai.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 新增知识文档的请求参数。
 */
public class KnowledgeDocumentRequest
{
    @NotBlank(message = "title 不能为空")
    @Size(max = 200, message = "title 最多 200 个字符")
    private String title;

    @NotBlank(message = "content 不能为空")
    @Size(max = 100000, message = "content 最多 100000 个字符")
    private String content;

    @Size(max = 500, message = "source 最多 500 个字符")
    private String source;

    public String getTitle()
    {
        return title;
    }

    public void setTitle(String title)
    {
        this.title = title;
    }

    public String getContent()
    {
        return content;
    }

    public void setContent(String content)
    {
        this.content = content;
    }

    public String getSource()
    {
        return source;
    }

    public void setSource(String source)
    {
        this.source = source;
    }
}
