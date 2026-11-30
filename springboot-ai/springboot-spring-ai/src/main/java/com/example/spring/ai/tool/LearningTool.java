package com.example.spring.ai.tool;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * 工具调用教学示例。返回固定知识，不访问外部服务，也不伪造实时数据。
 */
@Component
public class LearningTool
{
    public static final String CONTEXT_KEY = "toolInvocationRecorder";

    @Tool(name = "getLearningSummary", description = "查询 Spring AI 学习主题的本地知识摘要")
    public String getLearningSummary(
            @ToolParam(description = "学习主题，例如 Spring AI") String topic,
            ToolContext toolContext)
    {
        ToolInvocationRecorder recorder = (ToolInvocationRecorder) toolContext.getContext().get(CONTEXT_KEY);
        String normalizedTopic = topic == null ? "" : topic.trim();
        if (recorder != null)
        {
            recorder.record(normalizedTopic);
        }

        if (normalizedTopic.toLowerCase(Locale.ROOT).contains("spring ai"))
        {
            return "Spring AI 2.1 提供 ChatModel、EmbeddingModel、ChatClient、Tool Calling、"
                    + "结构化输出、RAG 和 Observation 等能力。本示例运行在 Spring Boot 4.2 上。";
        }
        return "本地示例知识库暂未收录该主题。";
    }
}
