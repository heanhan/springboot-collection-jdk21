package com.example.spring.ai.service;

import com.example.spring.ai.exception.AIServiceException;
import com.example.spring.ai.model.dto.ChatRequest;
import com.example.spring.ai.model.vo.ConversationChatResult;
import com.example.spring.ai.model.vo.ConversationHistoryResult;
import com.example.spring.ai.model.vo.ConversationMessageView;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.model.openai.autoconfigure.OpenAiChatProperties;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.session.EventFilter;
import org.springframework.ai.session.Session;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * 多轮会话服务。
 * SessionMemoryAdvisor 自动把历史消息拼到 Prompt 前面，并在模型回答后追加消息。
 */
@Service
public class ConversationService
{
    private static final Logger log = LoggerFactory.getLogger(ConversationService.class);

    private static final String DEFAULT_SYSTEM_PROMPT = "你是一位严谨的中文技术助手。"
            + "当前学习项目使用 Spring AI 2.1.0 和 Spring Boot 4.2.0。"
            + "请结合会话历史理解用户的问题，回答要清晰、准确、易懂。"
            + "不确定的信息要明确说明，不要编造事实。";

    private static final ZoneId DISPLAY_ZONE = ZoneId.of("Asia/Shanghai");

    @Resource
    private ChatClient conversationChatClient;

    @Resource
    private ChatModel chatModel;

    @Resource
    private SessionService sessionService;

    @Resource
    private OpenAiChatProperties chatProperties;

    public ConversationChatResult chat(ChatRequest request)
    {
        String conversationId = resolveConversationId(request.getConversationId());
        long startTime = System.currentTimeMillis();
        try
        {
            String systemPrompt = hasText(request.getSystemPrompt())
                    ? request.getSystemPrompt() : DEFAULT_SYSTEM_PROMPT;

            // advisors(...) 把本次请求绑定到指定会话。
            // 不传 conversationId 时这里使用新 UUID，因此不同请求不会意外共享历史。
            ChatClient.ChatClientRequestSpec requestSpec = conversationChatClient.prompt()
                    .system(systemPrompt)
                    .user(request.getMessage())
                    .advisors(SessionAdvisors.session(conversationId));

            OpenAiChatOptions defaultOptions = (OpenAiChatOptions) chatModel.getOptions();
            if (request.getTemperature() != null || request.getMaxTokens() != null)
            {
                OpenAiChatOptions.Builder optionsBuilder = defaultOptions.mutate();
                if (request.getTemperature() != null)
                {
                    optionsBuilder.temperature(request.getTemperature());
                }
                if (request.getMaxTokens() != null)
                {
                    optionsBuilder.maxTokens(request.getMaxTokens());
                }
                requestSpec.options(optionsBuilder);
            }

            String answer = requestSpec.call().content();
            if (!hasText(answer))
            {
                throw new AIServiceException("模型未返回有效的会话回答");
            }

            ConversationChatResult result = new ConversationChatResult();
            result.setConversationId(conversationId);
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
            log.error("会话问答失败，异常类型={}", exception.getClass().getName());
            throw new AIServiceException("会话问答失败，请检查本地模型服务");
        }
    }

    public ConversationHistoryResult history(String conversationId)
    {
        Session session = sessionService.findById(conversationId);
        if (session == null)
        {
            throw new AIServiceException(HttpStatus.NOT_FOUND, "会话不存在");
        }

        List<ConversationMessageView> messages = new ArrayList<ConversationMessageView>();
        List<SessionEvent> events = sessionService.getEvents(conversationId, EventFilter.active());
        for (SessionEvent event : events)
        {
            if (!event.hasMessage())
            {
                continue;
            }
            ConversationMessageView message = new ConversationMessageView();
            message.setRole(event.getMessageType().name().toLowerCase(Locale.ROOT));
            message.setContent(event.getMessage().getText());
            message.setCreatedAt(LocalDateTime.ofInstant(event.getTimestamp(), DISPLAY_ZONE));
            messages.add(message);
        }

        ConversationHistoryResult result = new ConversationHistoryResult();
        result.setConversationId(conversationId);
        result.setMessages(messages);
        return result;
    }

    public void delete(String conversationId)
    {
        if (sessionService.findById(conversationId) == null)
        {
            throw new AIServiceException(HttpStatus.NOT_FOUND, "会话不存在");
        }
        sessionService.delete(conversationId);
    }

    private String resolveConversationId(String conversationId)
    {
        if (hasText(conversationId))
        {
            return conversationId.trim();
        }
        return UUID.randomUUID().toString();
    }

    private boolean hasText(String text)
    {
        return text != null && !text.trim().isEmpty();
    }
}
