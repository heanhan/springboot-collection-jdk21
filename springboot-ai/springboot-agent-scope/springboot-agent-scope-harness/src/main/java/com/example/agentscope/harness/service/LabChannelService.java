package com.example.agentscope.harness.service;

import com.example.agentscope.harness.config.HarnessLabProperties;
import com.example.agentscope.harness.model.LabChatRequest;
import com.example.agentscope.harness.model.LabChatResponse;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.message.Msg;
import io.agentscope.harness.agent.HarnessAgent;
import io.agentscope.harness.agent.gateway.GatewayBootstrap;
import io.agentscope.harness.agent.gateway.channel.chatui.ChatUiChannel;
import io.agentscope.harness.agent.gateway.channel.chatui.OutboundEnvelope;
import io.agentscope.harness.agent.gateway.channel.chatui.SendOptions;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 知识点 17 Channel / Gateway：通过网关通道对话
 *
 * <p>与前面各服务「直接 call Agent」不同，这里把消息交给 ChatUiChannel，
 * 由网关按 (userId, sessionId) 路由到主 Agent（lab-harness）的一轮对话：
 * <br>1）chat —— send(SendOptions.of(userId, sessionId), text) 同步取回 Msg；
 * <br>2）streamEvents —— sendStream(...) 拿细粒度 AgentEvent 流（SSE 推送）；
 * <br>3）pollOutbound —— 取出网关缓冲的主动出站消息（演示出站投递队列）；
 * <br>4）info —— 导出网关与通道路由配置（主 Agent / 已注册 Agent / DmScope）。</p>
 *
 * <p>SendOptions 用业务标识直接表达路由意图：userId 决定命名空间隔离，
 * sessionId 决定会话；无需理解 DmScope 的会话归并规则。</p>
 */
@Service
public class LabChannelService {

    private final ChatUiChannel labChatUiChannel;
    private final GatewayBootstrap labGateway;
    private final Duration timeout;

    public LabChannelService(
            ChatUiChannel labChatUiChannel,
            GatewayBootstrap labGateway,
            HarnessLabProperties properties) {
        this.labChatUiChannel = labChatUiChannel;
        this.labGateway = labGateway;
        this.timeout = Duration.ofSeconds(properties.getTimeoutSeconds());
    }

    /**
     * 通道同步对话：消息经网关路由到主 Agent，block 取回最终回复
     */
    public LabChatResponse chat(LabChatRequest request) {
        String userId = normalizeUser(request.getUserId());
        SendOptions options = SendOptions.of(userId, request.getSessionId());
        long start = System.currentTimeMillis();
        Msg answer = labChatUiChannel.send(options, request.getMessage()).block(timeout);
        return new LabChatResponse(
                mainAgentName(),
                request.getSessionId(),
                answer == null ? "" : answer.getTextContent(),
                System.currentTimeMillis() - start);
    }

    /**
     * 通道事件流：sendStream 返回与直连 streamEvents 一致的细粒度 AgentEvent
     */
    public Flux<AgentEvent> streamEvents(LabChatRequest request) {
        String userId = normalizeUser(request.getUserId());
        SendOptions options = SendOptions.of(userId, request.getSessionId());
        return labChatUiChannel.sendStream(options, request.getMessage());
    }

    /**
     * 取出网关缓冲的主动出站消息（pollOutbound 会清空队列）。
     * 同步对话的回复直接由 send 返回，通常不进出站队列；
     * 出站队列主要承载子 Agent 暴露 / 主动推送等「非本轮请求-响应」的投递。
     */
    public Map<String, Object> pollOutbound() {
        List<OutboundEnvelope> envelopes = labChatUiChannel.pollOutbound();
        List<Map<String, Object>> items = new ArrayList<Map<String, Object>>();
        for (OutboundEnvelope envelope : envelopes) {
            Map<String, Object> entry = new LinkedHashMap<String, Object>();
            entry.put("address", envelope.address().toMap());
            entry.put("timestampMs", envelope.timestampMs());
            List<String> texts = new ArrayList<String>();
            for (Msg msg : envelope.messages()) {
                texts.add(msg.getTextContent() == null ? "" : msg.getTextContent());
            }
            entry.put("messages", texts);
            items.add(entry);
        }
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("drainedCount", items.size());
        root.put("remainingQueueSize", labChatUiChannel.outboundQueueSize());
        root.put("envelopes", items);
        return root;
    }

    /**
     * 网关与通道路由配置总览
     */
    public Map<String, Object> info() {
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("channelId", labChatUiChannel.channelId());
        root.put("mainAgentId", labGateway.mainAgentId());
        root.put("mainAgentName", mainAgentName());

        // 已注册进网关的 Agent（id → 名称）
        Map<String, Object> agents = new LinkedHashMap<String, Object>();
        for (Map.Entry<String, HarnessAgent> entry : labGateway.agents().entrySet()) {
            agents.put(entry.getKey(), entry.getValue().getName());
        }
        root.put("agents", agents);

        // 通道默认配置：DmScope.MAIN 表示所有对话归并到主会话；
        // 本服务用 SendOptions 显式指定 sessionId，绕开 DmScope 的归并规则
        root.put("dmScope", labChatUiChannel.config().dmScope().name());
        root.put("defaultAgentId", labChatUiChannel.config().defaultAgentId());
        root.put("outboundQueueSize", labChatUiChannel.outboundQueueSize());
        return root;
    }

    private String mainAgentName() {
        HarnessAgent main = labGateway.agents().get(labGateway.mainAgentId());
        return main == null ? labGateway.mainAgentId() : main.getName();
    }

    private String normalizeUser(String userId) {
        return userId == null || userId.trim().isEmpty() ? "local-demo-user" : userId.trim();
    }
}