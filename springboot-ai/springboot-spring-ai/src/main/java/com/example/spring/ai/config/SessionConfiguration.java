package com.example.spring.ai.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.EventFilter;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionRepository;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.time.Duration;

/**
 * 会话记忆配置。
 * memory 环境把会话保存在当前进程内，重启后数据会丢失；
 * 后续数据库环境只需提供另一个 SessionRepository Bean。
 */
@Configuration
public class SessionConfiguration
{
    private static final int MEMORY_MESSAGE_WINDOW = 20;

    @Bean
    @Profile("memory")
    public SessionRepository inMemorySessionRepository()
    {
        return InMemorySessionRepository.builder().build();
    }

    @Bean
    public SessionService sessionService(SessionRepository sessionRepository)
    {
        return DefaultSessionService.builder()
                .sessionRepository(sessionRepository)
                .defaultTimeToLive(Duration.ofDays(7))
                .build();
    }

    @Bean
    public ChatClient conversationChatClient(ChatModel chatModel, SessionService sessionService)
    {
        // SessionAdvisors 同时管理“一轮对话”和“历史消息”。
        // 消息窗口按事件计数，一轮通常包含一条用户消息和一条助手消息。
        return ChatClient.builder(chatModel)
                .defaultAdvisors(SessionAdvisors.builder(sessionService)
                        .memory(memory -> memory.eventFilter(EventFilter.lastN(MEMORY_MESSAGE_WINDOW)))
                        .build())
                .build();
    }
}
