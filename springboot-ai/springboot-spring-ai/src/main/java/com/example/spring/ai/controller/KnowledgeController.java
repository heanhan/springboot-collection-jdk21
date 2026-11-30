package com.example.spring.ai.controller;

import com.example.spring.ai.model.bo.KnowledgeDocument;
import com.example.spring.ai.model.dto.KnowledgeAskRequest;
import com.example.spring.ai.model.dto.KnowledgeDocumentRequest;
import com.example.spring.ai.model.dto.KnowledgeOrganizeRequest;
import com.example.spring.ai.model.dto.KnowledgeSearchRequest;
import com.example.spring.ai.model.vo.KnowledgeAskResult;
import com.example.spring.ai.model.vo.KnowledgeDocumentResult;
import com.example.spring.ai.model.vo.KnowledgeOrganizationResult;
import com.example.spring.ai.model.vo.KnowledgeSearchResult;
import com.example.spring.ai.model.vo.KnowledgeStatsResult;
import com.example.spring.ai.service.KnowledgeAssistantService;
import com.example.spring.ai.service.KnowledgeBaseService;
import com.example.spring.ai.service.KnowledgeOrganizationService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 知识库接口：入库、列表、详情、向量检索和知识整理。
 */
@RestController
@RequestMapping("/api/ai/knowledge")
public class KnowledgeController
{
    @Resource
    private KnowledgeBaseService knowledgeBaseService;

    @Resource
    private KnowledgeOrganizationService knowledgeOrganizationService;

    @Resource
    private KnowledgeAssistantService knowledgeAssistantService;

    @PostMapping("/documents")
    public KnowledgeDocumentResult addDocument(@Valid @RequestBody KnowledgeDocumentRequest request)
    {
        return knowledgeBaseService.addDocument(request);
    }

    @GetMapping("/documents")
    public List<KnowledgeDocument> listDocuments()
    {
        return knowledgeBaseService.listDocuments();
    }

    @GetMapping("/stats")
    public KnowledgeStatsResult stats()
    {
        return knowledgeBaseService.stats();
    }

    @GetMapping("/documents/{documentId}")
    public KnowledgeDocument getDocument(@PathVariable String documentId)
    {
        return knowledgeBaseService.getDocument(documentId);
    }

    @PostMapping("/search")
    public KnowledgeSearchResult search(@Valid @RequestBody KnowledgeSearchRequest request)
    {
        return knowledgeBaseService.search(request);
    }

    @PostMapping("/organize")
    public KnowledgeOrganizationResult organize(@Valid @RequestBody KnowledgeOrganizeRequest request)
    {
        return knowledgeOrganizationService.organize(request);
    }

    @PostMapping("/ask")
    public KnowledgeAskResult ask(@Valid @RequestBody KnowledgeAskRequest request)
    {
        return knowledgeAssistantService.ask(request);
    }
}
