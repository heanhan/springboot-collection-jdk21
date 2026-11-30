package com.example.spring.ai.controller;

import com.example.spring.ai.model.dto.EmbeddingRequest;
import com.example.spring.ai.model.vo.EmbeddingResult;
import com.example.spring.ai.service.EmbeddingService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Embedding 接口：返回浮点向量，供相似度计算和向量检索学习使用。
 */
@RestController
@RequestMapping("/api/ai")
public class EmbeddingController
{
    @Resource
    private EmbeddingService embeddingService;

    @PostMapping("/embedding")
    public EmbeddingResult embedding(@Valid @RequestBody EmbeddingRequest request)
    {
        return embeddingService.embed(request);
    }
}
