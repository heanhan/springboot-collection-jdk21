package com.example.agentscope.travel.controller;

import com.alibaba.fastjson2.JSON;
import com.example.agentscope.travel.api.TravelChatRequest;
import com.example.agentscope.travel.service.TravelGuideService;
import com.example.agentscope.travel.stream.TravelStreamEvent;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Streamable HTTP 流式问答端点（NDJSON 分块传输）。
 *
 * <p>协议特征：普通 HTTP 200 + Transfer-Encoding: chunked，
 * 响应体为逐行 JSON（Newline-Delimited JSON），每行一个完整事件对象。
 * 与 SSE 的区别：没有 event:/data: 分帧语义，没有自动重连，
 * 客户端用 fetch + ReadableStream 按换行符切割解析。</p>
 *
 * <p>事件语义与 SSE 完全一致：phase / delta / sources / done / error，
 * 共用 TravelGuideService.chatStream() 编排逻辑。</p>
 */
@RestController
@RequestMapping("/api/travel")
public class TravelHttpStreamController {

    private static final Logger log = LoggerFactory.getLogger(TravelHttpStreamController.class);

    private final TravelGuideService travelGuideService;

    public TravelHttpStreamController(TravelGuideService travelGuideService) {
        this.travelGuideService = travelGuideService;
    }

    /**
     * NDJSON 流式问答：请求体与 /chat 一致，响应为逐行 JSON 流。
     * Content-Type 使用 application/x-ndjson，每行格式：{"type":"...","data":{...}}\n
     */
    @PostMapping(value = "/chat/http-stream", produces = "application/x-ndjson")
    public StreamingResponseBody chatHttpStream(@Valid @RequestBody TravelChatRequest request) {
        log.info("POST /api/travel/chat/http-stream: sessionId={}", request.getSessionId());

        return outputStream -> {
            travelGuideService.chatStream(request)
                    .doOnNext(event -> writeLine(outputStream, event))
                    .doOnError(error -> {
                        log.error("NDJSON 流式问答失败：sessionId={}, error={}",
                                request.getSessionId(), error.getMessage());
                        writeLine(outputStream, TravelStreamEvent.error(
                                error.getMessage() == null ? "服务内部错误" : error.getMessage()));
                    })
                    .doOnComplete(() -> writeLine(outputStream, closeEvent()))
                    .blockLast();
        };
    }

    /**
     * 将一个事件序列化为一行 JSON 并立即 flush，确保客户端实时收到。
     */
    private void writeLine(OutputStream outputStream, TravelStreamEvent event) {
        try {
            Map<String, Object> line = new LinkedHashMap<String, Object>();
            line.put("type", event.getType());
            line.put("data", event.getData());
            String json = JSON.toJSONString(line);
            outputStream.write(json.getBytes(StandardCharsets.UTF_8));
            outputStream.write('\n');
            outputStream.flush();
        } catch (IOException exception) {
            throw new IllegalStateException("NDJSON 客户端已断开", exception);
        }
    }

    private TravelStreamEvent closeEvent() {
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        return new TravelStreamEvent("close", data);
    }
}