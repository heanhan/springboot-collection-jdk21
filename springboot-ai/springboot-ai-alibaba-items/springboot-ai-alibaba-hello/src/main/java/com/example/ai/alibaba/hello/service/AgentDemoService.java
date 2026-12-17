package com.example.ai.alibaba.hello.service;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.example.ai.alibaba.hello.model.dto.OrderQueryRequest;
import com.example.ai.alibaba.hello.tool.OrderQueryTools;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.stereotype.Service;

import java.util.function.Function;

/**
 * ReactAgent 入门示例服务
 *
 * <p>对应 SAA 2.1 Quick Start 的 Agent 写法：
 * 用 {@link FunctionToolCallback} 包装普通 Java 函数，
 * 再用 {@link ReactAgent} 把模型、系统提示、工具组装成一个可自主思考与调工具的小智能体。</p>
 */
@Service
public class AgentDemoService {

    private static final Logger log = LoggerFactory.getLogger(AgentDemoService.class);

    @Resource
    private ChatModel chatModel;

    @Resource
    private OrderQueryTools orderQueryTools;

    /**
     * 在方法内组装 ReactAgent，避免把构造细节散落在 Controller 中
     */
    private ReactAgent buildAgent() {
        // 1. 把订单查询逻辑包装成 FunctionToolCallback：
        //    函数入参是 OrderQueryRequest，出参是 String，模型调用时会按 inputType 生成 JSON Schema。
        Function<OrderQueryRequest, String> orderFunction =
                request -> orderQueryTools.queryOrderStatus(null == request ? null : request.getOrderId());
        FunctionToolCallback<OrderQueryRequest, String> orderToolCallback =
                FunctionToolCallback.builder("query_order_status", orderFunction)
                        .description("根据订单号查询订单当前状态，订单号格式如 A1001")
                        .inputType(OrderQueryRequest.class)
                        .build();

        // 2. ReactAgent 由模型 + 系统提示 + 工具组成，enableLogging 打印思考与工具调用过程
        return ReactAgent.builder()
                .name("hello_order_agent")
                .description("负责解答订单物流与状态问题的智能体")
                .model(chatModel)
                .systemPrompt("你是一个订单客服助手。回答订单状态前必须先调用 query_order_status 工具查询，"
                        + "查不到订单时如实告知用户，不要编造物流信息。")
                .tools(orderToolCallback)
                .enableLogging(true)
                .build();
    }

    /**
     * 运行一次 ReactAgent 对话
     *
     * @param message 用户问题
     * @return Agent 最终文本回答
     */
    public String chat(String message) {
        ReactAgent agent = buildAgent();
        try {
            return agent.call(message).getText();
        } catch (GraphRunnerException exception) {
            log.error("ReactAgent 执行失败：{}", exception.getMessage());
            throw new IllegalStateException("ReactAgent 执行失败：" + exception.getMessage(), exception);
        }
    }
}
