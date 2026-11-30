package com.example.spring.ai.controller;

import com.example.spring.ai.model.dto.ChatRequest;
import com.example.spring.ai.model.vo.ChatResult;
import com.example.spring.ai.service.ChatService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

/**
 * 问答接口：普通请求返回完整结果，流式请求通过 SSE 持续推送片段。
 */
@RestController
@RequestMapping("/api/ai")
public class ChatController
{
    @Resource
    private ChatService chatService;

    @PostMapping("/chat")
    public ChatResult chat(@Valid @RequestBody ChatRequest request)
    {
        return chatService.chat(request);
    }

    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> stream(@Valid @RequestBody ChatRequest request)
    {
        return chatService.stream(request);
    }
}
