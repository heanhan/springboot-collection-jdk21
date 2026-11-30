package com.example.spring.ai.service;

import com.example.spring.ai.exception.AIServiceException;
import com.example.spring.ai.model.bo.KnowledgeDocument;
import com.example.spring.ai.model.dto.KnowledgeOrganizeRequest;
import com.example.spring.ai.model.vo.KnowledgeOrganizationResult;
import com.example.spring.ai.model.vo.KnowledgeSummary;
import com.example.spring.ai.repository.KnowledgeDocumentRepository;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * 知识整理智能体：把长文档整理为标题、要点和结论。
 * 使用 ChatClient 的结构化输出能力，方便观察 JSON Schema 的生成与解析过程。
 */
@Service
public class KnowledgeOrganizationService
{
    private static final Logger log = LoggerFactory.getLogger(KnowledgeOrganizationService.class);

    private static final int MAX_MODEL_CONTENT_CHARS = 20000;

    @Resource
    private KnowledgeDocumentRepository documentRepository;

    @Resource
    private ChatModel chatModel;

    public KnowledgeOrganizationResult organize(KnowledgeOrganizeRequest request)
    {
        long startTime = System.currentTimeMillis();
        KnowledgeDocument document = documentRepository.findById(request.getDocumentId())
                .orElseThrow(() -> new AIServiceException(HttpStatus.NOT_FOUND, "知识文档不存在"));

        try
        {
            OpenAiChatOptions.Builder options = ((OpenAiChatOptions) chatModel.getOptions()).mutate()
                    .temperature(0.0)
                    .maxTokens(1200);
            String content = truncate(document.getContent(), MAX_MODEL_CONTENT_CHARS);
            KnowledgeSummary summary = ChatClient.create(chatModel)
                    .prompt()
                    .system("你是知识整理助手。请把文档整理为简洁、准确的中文知识卡片。"
                            + "必须严格返回 title、keyPoints、conclusion 三个字段，"
                            + "keyPoints 是字符串数组，不要添加 Markdown。")
                    .user("文档标题：" + document.getTitle() + "\n\n文档正文：\n" + content)
                    .options(options)
                    .call()
                    .entity(KnowledgeSummary.class);

            validateSummary(summary);
            documentRepository.updateSummary(document.getId(), summary);

            KnowledgeOrganizationResult result = new KnowledgeOrganizationResult();
            result.setDocumentId(document.getId());
            result.setSummary(summary);
            result.setDurationMillis(System.currentTimeMillis() - startTime);
            return result;
        }
        catch (AIServiceException exception)
        {
            throw exception;
        }
        catch (RuntimeException exception)
        {
            log.error("知识整理失败，异常类型={}", exception.getClass().getName());
            throw new AIServiceException("知识整理失败，请检查本地模型的结构化输出能力");
        }
    }

    private void validateSummary(KnowledgeSummary summary)
    {
        if (summary == null || summary.getTitle() == null || summary.getTitle().trim().isEmpty()
                || summary.getKeyPoints() == null || summary.getKeyPoints().isEmpty()
                || summary.getConclusion() == null || summary.getConclusion().trim().isEmpty())
        {
            throw new AIServiceException("模型返回的知识卡片字段不完整");
        }
    }

    private String truncate(String content, int maxLength)
    {
        if (content.length() <= maxLength)
        {
            return content;
        }
        return content.substring(0, maxLength) + "\n\n[正文过长，已截取前 " + maxLength + " 个字符]";
    }
}
