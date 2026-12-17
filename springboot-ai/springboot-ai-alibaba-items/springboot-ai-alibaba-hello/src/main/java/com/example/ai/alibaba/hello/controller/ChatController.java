package com.example.ai.alibaba.hello.controller;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import com.example.ai.alibaba.hello.model.dto.ChatRequest;
import com.example.ai.alibaba.hello.model.dto.SessionChatRequest;
import com.example.ai.alibaba.hello.model.vo.SessionChatVo;
import com.example.ai.alibaba.hello.model.vo.StructuredAnswerVo;
import com.example.ai.alibaba.hello.service.AgentDemoService;
import com.example.ai.alibaba.hello.tool.OrderQueryTools;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Spring AI Alibaba 2.1 入门示例接口（DashScope）
 *
 * <p>逐步演示 SAA / Spring AI 的常用能力：
 * <br>1）{@code GET  /ai/chat}          最简同步对话
 * <br>2）{@code GET  /ai/stream}        流式输出（SSE）
 * <br>3）{@code POST /ai/options}       覆盖模型参数（从默认 options 克隆后修改）
 * <br>4）{@code POST /ai/structured}    结构化输出（自动转 POJO）
 * <br>5）{@code GET  /ai/tool}          @Tool 注解工具调用
 * <br>6）{@code POST /ai/session/chat}  基于 Session 的多轮记忆
 * <br>7）{@code GET  /ai/agent}         ReactAgent + FunctionToolCallback 入门</p>
 */
@RestController
@RequestMapping("/ai")
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    /**
     * 普通 ChatClient：由 DashScope starter 自动装配的 ChatClient.Builder 构建
     */
    private final ChatClient chatClient;

    /**
     * 带 Session 记忆的 ChatClient：在 SessionConfiguration 中定义
     */
    private final ChatClient conversationChatClient;

    private final ChatModel chatModel;

    @Resource
    private OrderQueryTools orderQueryTools;

    @Resource
    private AgentDemoService agentDemoService;

    public ChatController(ChatClient.Builder builder,
                          ChatClient conversationChatClient,
                          ChatModel chatModel) {
        this.chatClient = builder.build();
        this.conversationChatClient = conversationChatClient;
        this.chatModel = chatModel;
    }

    /**
     * 1. 最简同步对话：GET /ai/chat?message=你好
     */
    @GetMapping("/chat")
    public String chat(@RequestParam(defaultValue = "你好，请简单介绍一下你自己") String message) {
        return chatClient.prompt()
                .user(message)
                .call()
                .content();
    }

    /**
     * 2. 流式输出（SSE）：GET /ai/stream?message=用三句话介绍杭州
     *
     * <p>用 SseEmitter 把 Flux 片段逐个推给浏览器；浏览器或 curl 可以边收边看。</p>
     */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestParam(defaultValue = "用三句话介绍杭州") String message) {
        SseEmitter emitter = new SseEmitter(0L);
        chatClient.prompt()
                .user(message)
                .stream()
                .content()
                .subscribe(
                        chunk -> {
                            try {
                                emitter.send(SseEmitter.event().data(chunk));
                            } catch (IOException exception) {
                                emitter.completeWithError(exception);
                            }
                        },
                        emitter::completeWithError,
                        emitter::complete);
        return emitter;
    }

    /**
     * 3. 覆盖模型参数：POST /ai/options {"message":"介绍一下西湖"}
     *
     * <p>Spring AI 2.1 的请求级 options 不会自动与模型默认 options 合并，
     * 所以先拿 chatModel.getOptions() 再 mutate()，避免丢失默认模型名等配置。</p>
     */
    @PostMapping("/options")
    public Map<String, Object> chatWithOptions(@Valid @RequestBody ChatRequest request) {
        DashScopeChatOptions defaultOptions = (DashScopeChatOptions) chatModel.getOptions();
        // options(...) 接收的是 Builder 而不是构建好的 ChatOptions 对象
        DashScopeChatOptions.Builder optionsBuilder = defaultOptions.mutate()
                .temperature(0.2)
                .maxTokens(200);

        String answer = chatClient.prompt()
                .options(optionsBuilder)
                .user(request.getMessage())
                .call()
                .content();

        DashScopeChatOptions appliedOptions = optionsBuilder.build();
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("answer", answer);
        result.put("model", appliedOptions.getModel());
        result.put("temperature", appliedOptions.getTemperature());
        result.put("maxTokens", appliedOptions.getMaxTokens());
        return result;
    }

    /**
     * 4. 结构化输出：POST /ai/structured {"message":"介绍一下杭州"}
     *
     * <p>entity(Class) 会自动让模型输出 JSON 并反序列化为 Java 对象。</p>
     */
    @PostMapping("/structured")
    public StructuredAnswerVo structured(@Valid @RequestBody ChatRequest request) {
        return chatClient.prompt()
                .system("请用 JSON 回答，字段包括 title（标题）、summary（一句话摘要）、keyPoints（三个要点字符串数组）。")
                .user(request.getMessage())
                .call()
                .entity(StructuredAnswerVo.class);
    }

    /**
     * 5. 工具调用（@Tool 注解方式）：GET /ai/tool?orderId=A1001
     *
     * <p>模型看到 query_order_status 工具描述后，会自己决定调用它并把返回值组织成最终回答。</p>
     */
    @GetMapping("/tool")
    public String toolCall(@RequestParam(defaultValue = "A1001") String orderId) {
        return chatClient.prompt()
                .system("你是订单客服，必须先调用 query_order_status 工具查询订单，再根据查询结果回答。")
                .user("请帮我查一下订单 " + orderId + " 现在是什么状态")
                .tools(orderQueryTools)
                .call()
                .content();
    }

    /**
     * 6. 多轮会话记忆：POST /ai/session/chat {"sessionId":"demo-1","message":"我叫小明"}
     *
     * <p>同一个 sessionId 的后续请求会带上历史消息；sessionId 为空则自动生成。</p>
     */
    @PostMapping("/session/chat")
    public SessionChatVo sessionChat(@Valid @RequestBody SessionChatRequest request) {
        String sessionId = null == request.getSessionId() || request.getSessionId().trim().isEmpty()
                ? UUID.randomUUID().toString()
                : request.getSessionId().trim();

        String answer = conversationChatClient.prompt()
                .system("你是一个简洁友好的中文助手，请结合会话历史回答用户问题。")
                .user(request.getMessage())
                .advisors(SessionAdvisors.session(sessionId))
                .call()
                .content();

        SessionChatVo vo = new SessionChatVo();
        vo.setSessionId(sessionId);
        vo.setAnswer(answer);
        return vo;
    }

    /**
     * 7. ReactAgent 入门：GET /ai/agent?message=帮我查订单 A1002
     */
    @GetMapping("/agent")
    public String agent(@RequestParam(defaultValue = "帮我查一下订单 A1002 的状态") String message) {
        log.info("ReactAgent 收到问题：{}", message);
        return agentDemoService.chat(message);
    }
}
