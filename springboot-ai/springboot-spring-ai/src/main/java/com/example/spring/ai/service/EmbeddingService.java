package com.example.spring.ai.service;

import com.example.spring.ai.exception.AIServiceException;
import com.example.spring.ai.model.dto.EmbeddingRequest;
import com.example.spring.ai.model.vo.EmbeddingResult;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.model.openai.autoconfigure.OpenAiEmbeddingProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Embedding 服务。向量结果保持请求顺序，便于后续计算余弦相似度或写入向量库。
 */
@Service
public class EmbeddingService
{
    private static final Logger log = LoggerFactory.getLogger(EmbeddingService.class);

    private static final int MAX_TEXT_LENGTH = 2000;

    @Resource
    private EmbeddingModel embeddingModel;

    @Resource
    private OpenAiEmbeddingProperties embeddingProperties;

    public EmbeddingResult embed(EmbeddingRequest request)
    {
        validateTexts(request.getTexts());
        long startTime = System.currentTimeMillis();
        try
        {
            List<String> texts = new ArrayList<String>(request.getTexts());
            EmbeddingResponse response = embeddingModel.embedForResponse(texts);
            if (response == null || response.getResults() == null
                    || response.getResults().size() != texts.size())
            {
                throw new AIServiceException("Embedding 模型返回的向量数量与请求不一致");
            }

            List<float[]> vectors = new ArrayList<float[]>();
            int dimension = response.getResults().get(0).getOutput().length;
            for (Embedding embedding : response.getResults())
            {
                if (embedding.getOutput().length != dimension)
                {
                    throw new AIServiceException("同一批次返回了不同维度的向量");
                }
                vectors.add(embedding.getOutput());
            }

            EmbeddingResult result = new EmbeddingResult();
            result.setModel(embeddingProperties.getModel());
            result.setCount(vectors.size());
            result.setDimension(dimension);
            result.setVectors(vectors);
            result.setDurationMillis(System.currentTimeMillis() - startTime);
            return result;
        }
        catch (AIServiceException exception)
        {
            throw exception;
        }
        catch (RuntimeException exception)
        {
            log.error("Embedding 调用失败，异常类型={}", exception.getClass().getName());
            throw new AIServiceException("Embedding 调用失败，请检查本地模型服务、模型名称和运行时 API Key");
        }
    }

    private void validateTexts(List<String> texts)
    {
        if (texts == null || texts.isEmpty())
        {
            throw new AIServiceException(HttpStatus.BAD_REQUEST, "texts 不能为空");
        }
        if (texts.size() > 8)
        {
            throw new AIServiceException(HttpStatus.BAD_REQUEST, "texts 最多包含 8 段文本");
        }
        for (String text : texts)
        {
            if (text == null || text.trim().isEmpty())
            {
                throw new AIServiceException(HttpStatus.BAD_REQUEST, "texts 中的每一段文本都不能为空");
            }
            if (text.length() > MAX_TEXT_LENGTH)
            {
                throw new AIServiceException(HttpStatus.BAD_REQUEST, "每段文本最多 2000 个字符");
            }
        }
    }
}
