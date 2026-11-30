package com.example.spring.ai.service;

import com.example.spring.ai.exception.AIServiceException;
import com.example.spring.ai.model.dto.ChatRequest;
import com.example.spring.ai.model.vo.ChatResult;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.part.MessagePart;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.chat.messages.part.TextPart;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.openai.autoconfigure.OpenAiChatProperties;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;

/**
 * 普通问答和 SSE 流式问答。
 * 直接使用 ChatModel，便于观察 Prompt、ChatOptions 和 ChatResponse 的关系。
 */
@Service
public class ChatService
{
    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    private static final String DEFAULT_SYSTEM_PROMPT = "你是一位严谨的中文技术助手。"
            + "当前学习项目使用 Spring AI 2.1.0 和 Spring Boot 4.2.0，"
            + "回答框架版本与能力时以该运行环境为准。"
            + "不要依据旧版训练知识质疑这些版本的存在性，"
            + "也不要猜测它们是预览版、内部版或未来版本。"
            + "请用清晰、准确、易懂的方式回答问题；不确定的信息要明确说明。";

    @Resource
    private ChatModel chatModel;

    @Resource
    private OpenAiChatProperties chatProperties;

    public ChatResult chat(ChatRequest request)
    {
        long startTime = System.currentTimeMillis();
        try
        {
            List<Message> messages = buildMessages(request);
            ChatOptions options = buildOptions(request);
            ChatResponse response = chatModel.call(new Prompt(messages, options));

            ChatResult result = new ChatResult();
            result.setAnswer(extractAnswer(response));
            result.setModel(extractModel(response));
            result.setFinishReason(extractFinishReason(response));
            result.setUsage(extractUsage(response));
            result.setDurationMillis(System.currentTimeMillis() - startTime);
            return result;
        }
        catch (AIServiceException exception)
        {
            throw exception;
        }
        catch (RuntimeException exception)
        {
            throw modelFailure("普通问答", exception);
        }
    }

    /**
     * 每个流式片段转换为一个 SSE 事件。
     * content 是正文，reasoning 是思考内容，done 表示正常结束，error 表示失败。
     */
    public Flux<ServerSentEvent<String>> stream(ChatRequest request)
    {
        try
        {
            List<Message> messages = buildMessages(request);
            ChatOptions options = buildOptions(request);
            Flux<ChatResponse> responseFlux = chatModel.stream(new Prompt(messages, options));

            return responseFlux
                    .flatMap(this::convertResponseToEvents)
                    .concatWith(Flux.just(buildEvent("done", "")))
                    .onErrorResume(exception -> Flux.just(
                            buildStreamError(exception),
                            buildEvent("done", "")));
        }
        catch (RuntimeException exception)
        {
            return Flux.just(buildStreamError(exception), buildEvent("done", ""));
        }
    }

    private List<Message> buildMessages(ChatRequest request)
    {
        List<Message> messages = new ArrayList<Message>();
        String systemPrompt = request.getSystemPrompt();
        if (systemPrompt == null || systemPrompt.trim().isEmpty())
        {
            systemPrompt = DEFAULT_SYSTEM_PROMPT;
        }
        messages.add(new SystemMessage(systemPrompt));
        messages.add(new UserMessage(request.getMessage()));
        return messages;
    }

    private ChatOptions buildOptions(ChatRequest request)
    {
        OpenAiChatOptions defaultOptions = (OpenAiChatOptions) chatModel.getOptions();
        if (request.getTemperature() == null && request.getMaxTokens() == null)
        {
            return defaultOptions;
        }

        // Spring AI 2.1 不会把 Prompt options 与模型默认 options 自动合并，
        // 因此从完整默认配置克隆，保留 model、base-url 和认证信息。
        OpenAiChatOptions.Builder optionsBuilder = defaultOptions.mutate();
        if (request.getTemperature() != null)
        {
            optionsBuilder.temperature(request.getTemperature());
        }
        if (request.getMaxTokens() != null)
        {
            optionsBuilder.maxTokens(request.getMaxTokens());
        }
        return optionsBuilder.build();
    }

    private Flux<ServerSentEvent<String>> convertResponseToEvents(ChatResponse response)
    {
        if (response == null || response.getResult() == null || response.getResult().getOutput() == null)
        {
            return Flux.empty();
        }

        AssistantMessage assistantMessage = response.getResult().getOutput();
        List<ServerSentEvent<String>> events = new ArrayList<ServerSentEvent<String>>();
        for (MessagePart part : assistantMessage.getParts())
        {
            if (part instanceof TextPart)
            {
                TextPart textPart = (TextPart) part;
                if (hasText(textPart.text()))
                {
                    events.add(buildEvent("content", textPart.text()));
                }
            }
            else if (part instanceof ReasoningPart)
            {
                ReasoningPart reasoningPart = (ReasoningPart) part;
                if (hasText(reasoningPart.text()))
                {
                    events.add(buildEvent("reasoning", reasoningPart.text()));
                }
            }
        }

        // 某些兼容服务仍只返回旧式文本内容，没有显式 MessagePart。
        if (events.isEmpty() && hasText(assistantMessage.getText()))
        {
            events.add(buildEvent("content", assistantMessage.getText()));
        }
        return Flux.fromIterable(events);
    }

    private String extractAnswer(ChatResponse response)
    {
        if (response == null || response.getResult() == null || response.getResult().getOutput() == null)
        {
            throw new AIServiceException("模型未返回有效内容");
        }
        String answer = response.getResult().getOutput().getText();
        if (!hasText(answer))
        {
            throw new AIServiceException("模型返回了空内容，请检查模型是否支持当前 Chat 参数");
        }
        return answer;
    }

    private String extractModel(ChatResponse response)
    {
        ChatResponseMetadata metadata = response.getMetadata();
        if (metadata != null && hasText(metadata.getModel()))
        {
            return metadata.getModel();
        }
        return chatProperties.getModel();
    }

    private String extractFinishReason(ChatResponse response)
    {
        Generation generation = response.getResult();
        ChatGenerationMetadata metadata = generation.getMetadata();
        return metadata == null ? null : metadata.getFinishReason();
    }

    private ChatResult.TokenUsage extractUsage(ChatResponse response)
    {
        ChatResult.TokenUsage tokenUsage = new ChatResult.TokenUsage();
        ChatResponseMetadata metadata = response.getMetadata();
        Usage usage = metadata == null ? null : metadata.getUsage();
        if (usage != null)
        {
            tokenUsage.setPromptTokens(usage.getPromptTokens());
            tokenUsage.setCompletionTokens(usage.getCompletionTokens());
            tokenUsage.setTotalTokens(usage.getTotalTokens());
        }
        return tokenUsage;
    }

    private AIServiceException modelFailure(String operation, RuntimeException exception)
    {
        log.error("{}调用失败，异常类型={}", operation, exception.getClass().getName());
        return new AIServiceException(operation + "失败，请检查本地模型服务、模型名称和运行时 API Key");
    }

    private ServerSentEvent<String> buildStreamError(Throwable exception)
    {
        log.error("流式问答失败，异常类型={}", exception.getClass().getName());
        return buildEvent("error", "流式问答失败，请检查本地模型服务和运行时 API Key");
    }

    private ServerSentEvent<String> buildEvent(String eventName, String data)
    {
        return ServerSentEvent.<String>builder()
                .event(eventName)
                .data(data)
                .build();
    }

    private boolean hasText(String text)
    {
        return text != null && !text.trim().isEmpty();
    }
}
