package com.example.agentscope.travel.controller;

import com.example.agentscope.travel.api.TravelChatRequest;
import com.example.agentscope.travel.api.TravelChatResponse;
import com.example.agentscope.travel.service.TravelGuideService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/travel")
public class TravelChatController {

    private static final Logger log = LoggerFactory.getLogger(TravelChatController.class);

    private final TravelGuideService travelGuideService;

    public TravelChatController(TravelGuideService travelGuideService) {
        this.travelGuideService = travelGuideService;
    }

    @PostMapping("/chat")
    public TravelChatResponse chat(@Valid @RequestBody TravelChatRequest request) {
        log.info("POST /api/travel/chat: sessionId={}", request.getSessionId());
        log.debug("Chat request body: sessionId={}, message={}",
                request.getSessionId(), request.getMessage());
        return travelGuideService.chat(request);
    }
}
