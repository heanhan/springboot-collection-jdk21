package com.example.spring.ai.mcp;

import com.example.spring.ai.exception.AIServiceException;
import com.example.spring.ai.model.dto.KnowledgeSearchRequest;
import com.example.spring.ai.model.vo.KnowledgeSearchResult;
import com.example.spring.ai.model.vo.KnowledgeStatsResult;
import com.example.spring.ai.service.KnowledgeBaseService;
import jakarta.annotation.Resource;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * MCP Server 工具：把已有知识库能力暴露给支持 MCP 的客户端。
 * 两个工具都是只读操作，不会修改知识文档或会话。
 */
@Component
public class KnowledgeMcpTools
{
    private static final int DEFAULT_TOP_K = 5;

    private static final int MAX_TOP_K = 20;

    private static final int MAX_QUERY_LENGTH = 2000;

    @Resource
    private KnowledgeBaseService knowledgeBaseService;

    @McpTool(
            name = "search_knowledge",
            description = "检索本地知识库，返回与问题相关的知识片段、标题和相似度。",
            title = "知识库检索",
            generateOutputSchema = true,
            annotations = @McpTool.McpAnnotations(
                    title = "知识库检索",
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public KnowledgeSearchResult searchKnowledge(
            @McpToolParam(description = "要检索的问题，不能为空，最多 2000 个字符") String query,
            @McpToolParam(description = "返回片段数量，1 到 20；不传时默认 5", required = false) Integer topK)
    {
        if (query == null || query.trim().isEmpty())
        {
            throw new AIServiceException(HttpStatus.BAD_REQUEST, "query 不能为空");
        }

        String normalizedQuery = query.trim();
        if (normalizedQuery.length() > MAX_QUERY_LENGTH)
        {
            throw new AIServiceException(HttpStatus.BAD_REQUEST, "query 最多 2000 个字符");
        }

        int normalizedTopK = topK == null ? DEFAULT_TOP_K : topK;
        if (normalizedTopK < 1 || normalizedTopK > MAX_TOP_K)
        {
            throw new AIServiceException(HttpStatus.BAD_REQUEST, "topK 必须在 1 到 20 之间");
        }

        KnowledgeSearchRequest request = new KnowledgeSearchRequest();
        request.setQuery(normalizedQuery);
        request.setTopK(normalizedTopK);
        return knowledgeBaseService.search(request);
    }

    @McpTool(
            name = "get_knowledge_stats",
            description = "查询知识库统计，包括知识文档、切片和向量数量。",
            title = "知识库统计",
            generateOutputSchema = true,
            annotations = @McpTool.McpAnnotations(
                    title = "知识库统计",
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public KnowledgeStatsResult getKnowledgeStats()
    {
        return knowledgeBaseService.stats();
    }
}
