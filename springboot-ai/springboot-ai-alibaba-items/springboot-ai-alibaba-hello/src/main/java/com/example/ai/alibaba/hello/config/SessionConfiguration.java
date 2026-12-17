package com.example.ai.alibaba.hello.config;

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

import java.time.Duration;

/**
 * 会话记忆配置
 *
 * <p>Spring AI 2.1 已弃用 ChatMemory，改用 Session 保存会话事件：
 * {@link InMemorySessionRepository} 把会话存在当前进程内存中，重启即清空；
 * {@link SessionAdvisors} 负责把历史消息拼进 Prompt，并在模型回答后追加事件。</p>
 */
@Configuration
public class SessionConfiguration {

    /**
     * 记忆窗口：最多带回最近 20 条事件（一轮对话通常包含用户消息和助手消息各 1 条）
     */
    private static final int MEMORY_MESSAGE_WINDOW = 20;

    @Bean
    public SessionRepository inMemorySessionRepository() {
        return InMemorySessionRepository.builder().build();
    }

    @Bean
    public SessionService sessionService(SessionRepository sessionRepository) {
        return DefaultSessionService.builder()
                .sessionRepository(sessionRepository)
                .defaultTimeToLive(Duration.ofDays(7))
                .build();
    }

    /**
     * 带会话记忆的 ChatClient，供多轮对话接口使用
     */
    @Bean
    public ChatClient conversationChatClient(ChatModel chatModel, SessionService sessionService) {
        return ChatClient.builder(chatModel)
                .defaultAdvisors(SessionAdvisors.builder(sessionService)
                        .memory(memory -> memory.eventFilter(EventFilter.lastN(MEMORY_MESSAGE_WINDOW)))
                        .build())
                .build();
    }
}
