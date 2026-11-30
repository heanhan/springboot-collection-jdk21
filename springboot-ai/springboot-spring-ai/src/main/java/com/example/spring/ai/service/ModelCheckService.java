package com.example.spring.ai.service;

import com.example.spring.ai.exception.AIServiceException;
import com.example.spring.ai.model.dto.ChatRequest;
import com.example.spring.ai.model.dto.EmbeddingRequest;
import com.example.spring.ai.model.vo.ChatResult;
import com.example.spring.ai.model.vo.EmbeddingResult;
import com.example.spring.ai.model.vo.ModelCheckResult;
import jakarta.annotation.Resource;
import org.springframework.ai.model.openai.autoconfigure.OpenAiChatProperties;
import org.springframework.ai.model.openai.autoconfigure.OpenAiEmbeddingProperties;
import org.springframework.stereotype.Service;

import java.util.Collections;

/**
 * 分别真实调用 Chat 和 Embedding，任何一侧失败都不会把整体检查标记为成功。
 */
@Service
public class ModelCheckService
{
    @Resource
    private ChatService chatService;

    @Resource
    private EmbeddingService embeddingService;

    @Resource
    private OpenAiChatProperties chatProperties;

    @Resource
    private OpenAiEmbeddingProperties embeddingProperties;

    public ModelCheckResult checkModels()
    {
        long startTime = System.currentTimeMillis();
        ModelCheckResult result = new ModelCheckResult();

        ModelCheckResult.ModelStatus chatStatus = checkChat();
        ModelCheckResult.ModelStatus embeddingStatus = checkEmbedding();
        result.setChat(chatStatus);
        result.setEmbedding(embeddingStatus);
        result.setAvailable(chatStatus.isAvailable() && embeddingStatus.isAvailable());
        result.setDurationMillis(System.currentTimeMillis() - startTime);
        return result;
    }

    private ModelCheckResult.ModelStatus checkChat()
    {
        long startTime = System.currentTimeMillis();
        ModelCheckResult.ModelStatus status = new ModelCheckResult.ModelStatus();
        status.setModel(chatProperties.getModel());
        try
        {
            ChatRequest request = new ChatRequest();
            request.setMessage("请只回复：连接成功");
            request.setMaxTokens(512);
            ChatResult chatResult = chatService.chat(request);
            status.setAvailable(true);
            status.setDetail(chatResult.getAnswer());
        }
        catch (AIServiceException exception)
        {
            status.setAvailable(false);
            status.setDetail(exception.getMessage());
        }
        status.setDurationMillis(System.currentTimeMillis() - startTime);
        return status;
    }

    private ModelCheckResult.ModelStatus checkEmbedding()
    {
        long startTime = System.currentTimeMillis();
        ModelCheckResult.ModelStatus status = new ModelCheckResult.ModelStatus();
        status.setModel(embeddingProperties.getModel());
        try
        {
            EmbeddingRequest request = new EmbeddingRequest();
            request.setTexts(Collections.singletonList("用于检查 Embedding 模型连通性的文本"));
            EmbeddingResult embeddingResult = embeddingService.embed(request);
            status.setAvailable(true);
            status.setDetail("成功生成向量，维度=" + embeddingResult.getDimension());
        }
        catch (AIServiceException exception)
        {
            status.setAvailable(false);
            status.setDetail(exception.getMessage());
        }
        status.setDurationMillis(System.currentTimeMillis() - startTime);
        return status;
    }
}
