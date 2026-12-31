package com.example.agentscope.travel.stream;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 流式问答事件：SSE / Streamable HTTP / WebSocket 三种传输共用同一套事件语义。
 *
 * <p>事件类型：
 * <br>phase —— 编排阶段进度（routing / retrieving / specialist / guide）；
 * <br>delta —— 指南 Agent 逐字增量文本；
 * <br>sources —— 知识来源列表（与答案引用编号对应）；
 * <br>done —— 本轮完成，携带路由元数据；
 * <br>error —— 异常信息。</p>
 */
public class TravelStreamEvent {

    private final String type;
    private final Map<String, Object> data;

    public TravelStreamEvent(String type, Map<String, Object> data) {
        this.type = type;
        this.data = data;
    }

    public String getType() {
        return type;
    }

    public Map<String, Object> getData() {
        return data;
    }

    public static TravelStreamEvent phase(String stage, String label) {
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("stage", stage);
        data.put("label", label);
        return new TravelStreamEvent("phase", data);
    }

    public static TravelStreamEvent delta(String text) {
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("text", text);
        return new TravelStreamEvent("delta", data);
    }

    public static TravelStreamEvent sources(Object knowledgeSources) {
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("items", knowledgeSources);
        return new TravelStreamEvent("sources", data);
    }

    public static TravelStreamEvent done(String sessionId, String routedAgent, String routeReason, String notice) {
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("sessionId", sessionId);
        data.put("routedAgent", routedAgent);
        data.put("routeReason", routeReason);
        data.put("notice", notice);
        return new TravelStreamEvent("done", data);
    }

    public static TravelStreamEvent error(String message) {
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("message", message);
        return new TravelStreamEvent("error", data);
    }
}