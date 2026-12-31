package com.example.agentscope.harness.model;

/**
 * 结构化输出演示：意图分类结果
 *
 * <p>ReActAgent.call(msgs, LabRouteDecision.class, ctx) 会注册一个
 * generate_response 工具，其参数 Schema 由本类字段生成；
 * 模型「调用」该工具即完成结构化输出，框架把参数反序列化为本类，
 * 通过 Msg.getStructuredData(LabRouteDecision.class) 取回。</p>
 */
public class LabRouteDecision {

    /**
     * 意图：WEATHER / BUDGET / ITINERARY / OTHER
     */
    private String intent;

    /**
     * 判断依据（一句中文）
     */
    private String reason;

    public String getIntent() {
        return intent;
    }

    public void setIntent(String intent) {
        this.intent = intent;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}