package com.example.spring.ai.controller;

import com.example.spring.ai.model.dto.ChatRequest;
import com.example.spring.ai.model.vo.ConversationChatResult;
import com.example.spring.ai.model.vo.ConversationHistoryResult;
import com.example.spring.ai.service.ConversationService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 会话接口：多轮聊天、历史查询和会话删除。
 */
@RestController
@RequestMapping("/api/ai/conversations")
public class ConversationController
{
    @Resource
    private ConversationService conversationService;

    @PostMapping("/chat")
    public ConversationChatResult chat(@Valid @RequestBody ChatRequest request)
    {
        return conversationService.chat(request);
    }

    @GetMapping("/{conversationId}")
    public ConversationHistoryResult history(@PathVariable String conversationId)
    {
        return conversationService.history(conversationId);
    }

    @DeleteMapping("/{conversationId}")
    public void delete(@PathVariable String conversationId)
    {
        conversationService.delete(conversationId);
    }
}
