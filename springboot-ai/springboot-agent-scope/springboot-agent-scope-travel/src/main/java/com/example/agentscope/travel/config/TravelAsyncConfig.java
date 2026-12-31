package com.example.agentscope.travel.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.AsyncSupportConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 异步请求超时配置。
 * StreamingResponseBody 默认 30 秒超时，模型生成可能超过此时间，
 * 设为 5 分钟以覆盖完整编排流程。
 */
@Configuration
public class TravelAsyncConfig implements WebMvcConfigurer {

    @Override
    public void configureAsyncSupport(AsyncSupportConfigurer configurer) {
        configurer.setDefaultTimeout(300_000L);
    }
}