package com.example.spring.ai.service;

import com.example.spring.ai.model.vo.KnowledgeSummary;
import com.example.spring.ai.model.vo.StructuredOutputCheckResult;
import com.example.spring.ai.model.vo.ToolCallingCheckResult;
import com.example.spring.ai.tool.LearningTool;
import com.example.spring.ai.tool.ToolInvocationRecorder;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.model.openai.autoconfigure.OpenAiChatProperties;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 本地兼容服务的 Tool Calling 和 JSON Schema 能力探测。
 * 探测失败是有效结果，不能为了演示成功而伪造工具调用或结构化数据。
 */
@Service
public class CapabilityService
{
    private static final Logger log = LoggerFactory.getLogger(CapabilityService.class);

    @Resource
    private ChatModel chatModel;

    @Resource
    private OpenAiChatProperties chatProperties;

    @Resource
    private LearningTool learningTool;

    public ToolCallingCheckResult checkToolCalling()
    {
        long startTime = System.currentTimeMillis();
        ToolCallingCheckResult result = new ToolCallingCheckResult();
        ToolInvocationRecorder recorder = new ToolInvocationRecorder();
        Map<String, Object> contextMap = new HashMap<String, Object>();
        contextMap.put(LearningTool.CONTEXT_KEY, recorder);

        try
        {
            OpenAiChatOptions.Builder options = ((OpenAiChatOptions) chatModel.getOptions()).mutate()
                    .temperature(0.0)
                    .maxTokens(1024);
            String answer = ChatClient.create(chatModel)
                    .prompt()
                    .system("你是工具调用教学助手。需要查询 Spring AI 学习摘要时，必须调用提供的工具。")
                    .user("请调用 getLearningSummary 工具查询 Spring AI，并根据工具结果用中文简要说明。")
                    .tools(learningTool)
                    .toolContext(contextMap)
                    .options(options)
                    .call()
                    .content();

            List<String> topics = recorder.getTopics();
            result.setSupported(!topics.isEmpty());
            result.setInvocationCount(topics.size());
            result.setTopics(topics);
            result.setAnswer(answer == null ? "" : answer);
            if (result.isSupported())
            {
                result.setMessage("模型已发起工具调用，Spring AI 已执行本地工具。");
            }
            else
            {
                result.setMessage("模型未发起工具调用，当前本地服务可能不支持或未选择 Tool Calling。");
            }
        }
        catch (RuntimeException exception)
        {
            log.error("Tool Calling 探测失败，异常类型={}", exception.getClass().getName());
            result.setSupported(false);
            result.setInvocationCount(0);
            result.setTopics(recorder.getTopics());
            result.setMessage("Tool Calling 探测失败，请检查本地服务对 tools 参数的支持。");
        }
        result.setDurationMillis(System.currentTimeMillis() - startTime);
        return result;
    }

    public StructuredOutputCheckResult checkStructuredOutput()
    {
        long startTime = System.currentTimeMillis();
        StructuredOutputCheckResult result = new StructuredOutputCheckResult();
        try
        {
            OpenAiChatOptions.Builder options = ((OpenAiChatOptions) chatModel.getOptions()).mutate()
                    .temperature(0.0)
                    .maxTokens(1024);
            KnowledgeSummary summary = ChatClient.create(chatModel)
                    .prompt()
                    .system("你是知识整理助手。请严格按指定 JSON 结构输出，不要添加 Markdown。")
                    .user("请把以下内容整理成知识卡片：Spring AI 2.1 基于 Spring Boot 4.2，"
                            + "提供 ChatModel、EmbeddingModel、ChatClient、Tool Calling、结构化输出和 RAG。"
                            + "字段必须为 title、keyPoints、conclusion；keyPoints 是字符串数组。")
                    .options(options)
                    .call()
                    .entity(KnowledgeSummary.class);

            if (summary == null || summary.getTitle() == null || summary.getKeyPoints() == null
                    || summary.getConclusion() == null)
            {
                throw new IllegalStateException("结构化字段不完整");
            }
            result.setSupported(true);
            result.setSummary(summary);
            result.setMessage("本地服务已返回可解析的结构化结果。");
        }
        catch (RuntimeException exception)
        {
            log.error("结构化输出探测失败，异常类型={}", exception.getClass().getName());
            result.setSupported(false);
            result.setMessage("结构化输出探测失败，当前本地服务可能不支持 JSON Schema。");
        }
        result.setDurationMillis(System.currentTimeMillis() - startTime);
        return result;
    }

    public String getConfiguredChatModel()
    {
        return chatProperties.getModel();
    }
}
