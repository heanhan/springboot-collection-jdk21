package com.example.spring.ai.model.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 文本向量化请求。第一阶段限制批量条数，便于观察模型输出和排查问题。
 */
public class EmbeddingRequest
{
    @NotEmpty(message = "texts 不能为空")
    @Size(max = 8, message = "texts 最多包含 8 段文本")
    private List<String> texts;

    public List<String> getTexts()
    {
        return texts;
    }

    public void setTexts(List<String> texts)
    {
        this.texts = texts;
    }
}
