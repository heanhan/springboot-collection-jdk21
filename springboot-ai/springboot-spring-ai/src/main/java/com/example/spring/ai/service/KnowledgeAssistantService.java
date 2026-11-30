package com.example.spring.ai.service;

import com.example.spring.ai.exception.AIServiceException;
import com.example.spring.ai.model.dto.KnowledgeAskRequest;
import com.example.spring.ai.model.dto.KnowledgeSearchRequest;
import com.example.spring.ai.model.vo.KnowledgeAskResult;
import com.example.spring.ai.model.vo.KnowledgeHit;
import com.example.spring.ai.model.vo.KnowledgeSearchResult;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.model.openai.autoconfigure.OpenAiChatProperties;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 基于检索结果的知识问答。
 * 先检索知识片段，再把片段和问题一起交给模型，流程透明，适合作为 RAG 入门示例。
 */
@Service
public class KnowledgeAssistantService
{
    private static final Logger log = LoggerFactory.getLogger(KnowledgeAssistantService.class);

    private static final String RAG_SYSTEM_PROMPT = "你是基于知识库回答问题的中文技术助手。"
            + "只能依据提供的知识片段回答，不要编造知识库中不存在的事实。"
            + "如果知识片段不足以回答问题，请明确说明无法确定。"
            + "回答时使用 [1]、[2] 这样的编号标注引用来源。";

    @Resource
    private KnowledgeBaseService knowledgeBaseService;

    @Resource
    private ChatModel chatModel;

    @Resource
    private ChatClient conversationChatClient;

    @Resource
    private OpenAiChatProperties chatProperties;

    public KnowledgeAskResult ask(KnowledgeAskRequest request)
    {
        long startTime = System.currentTimeMillis();
        int topK = request.getTopK() == null ? 5 : request.getTopK();
        KnowledgeSearchRequest searchRequest = new KnowledgeSearchRequest();
        searchRequest.setQuery(request.getQuestion());
        searchRequest.setTopK(topK);
        KnowledgeSearchResult searchResult = knowledgeBaseService.search(searchRequest);
        List<KnowledgeHit> hits = searchResult.getHits();

        KnowledgeAskResult result = new KnowledgeAskResult();
        result.setConversationId(request.getConversationId());
        result.setHits(hits);
        if (hits.isEmpty())
        {
            result.setAnswer("知识库中未检索到相关片段，暂时无法回答该问题。");
            result.setModel(chatProperties.getModel());
            result.setDurationMillis(System.currentTimeMillis() - startTime);
            return result;
        }

        try
        {
            OpenAiChatOptions.Builder options = ((OpenAiChatOptions) chatModel.getOptions()).mutate()
                    .temperature(0.0)
                    .maxTokens(1200);
            boolean useConversationMemory = request.getConversationId() != null
                    && !request.getConversationId().trim().isEmpty();
            ChatClient chatClient = useConversationMemory
                    ? conversationChatClient : ChatClient.create(chatModel);

            // 检索片段放在系统提示词中，Session 只保存用户问题和助手回答，
            // 避免把整段检索原文重复写入每一轮会话历史。
            String systemPrompt = RAG_SYSTEM_PROMPT + "\n\n知识片段：\n" + buildContext(hits);
            ChatClient.ChatClientRequestSpec requestSpec = chatClient.prompt()
                    .system(systemPrompt)
                    .user(request.getQuestion())
                    .options(options);
            if (useConversationMemory)
            {
                requestSpec.advisors(SessionAdvisors.session(request.getConversationId().trim()));
            }
            String answer = requestSpec.call().content();
            if (answer == null || answer.trim().isEmpty())
            {
                throw new AIServiceException("模型未返回有效的知识问答结果");
            }
            result.setAnswer(answer);
            result.setModel(chatProperties.getModel());
            result.setDurationMillis(System.currentTimeMillis() - startTime);
            return result;
        }
        catch (AIServiceException exception)
        {
            throw exception;
        }
        catch (RuntimeException exception)
        {
            log.error("知识问答失败，异常类型={}", exception.getClass().getName());
            throw new AIServiceException("知识问答失败，请检查本地模型服务");
        }
    }

    private String buildContext(List<KnowledgeHit> hits)
    {
        StringBuilder context = new StringBuilder();
        for (int index = 0; index < hits.size(); index++)
        {
            KnowledgeHit hit = hits.get(index);
            context.append("[").append(index + 1).append("] ")
                    .append(hit.getTitle()).append("（片段 ").append(hit.getChunkIndex()).append("）\n")
                    .append(hit.getContent()).append("\n\n");
        }
        return context.toString();
    }
}
