package com.example.ai.alibaba.tcm;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 中医多智能体示例启动类
 *
 * <p>基于 Spring AI Alibaba 2.1.0.1 Agent Framework 与 Spring AI 2.1.0：
 * <br>1）张仲景专家 Agent（ReactAgent + Skills + 中医工具）
 * <br>2）急诊分诊 Agent（StateGraph 条件路由：危险信号走急诊节点，其余走专家节点）
 * <br>3）对话模型使用本地 OpenAI 兼容服务（如 oMLX / vLLM），不依赖云端 API Key。</p>
 */
@SpringBootApplication
public class TcmApplication {

    public static void main(String[] args) {
        SpringApplication.run(TcmApplication.class, args);
    }
}
