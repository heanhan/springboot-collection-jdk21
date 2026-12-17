package com.example.ai.alibaba.hello.model.dto;

/**
 * ReactAgent 工具入参
 *
 * <p>FunctionToolCallback 会根据该类的字段生成入参 JSON Schema，
 * 模型调用工具时会按 Schema 组装 JSON 再反序列化成该对象。</p>
 */
public class OrderQueryRequest {

    /**
     * 订单号
     */
    private String orderId;

    public String getOrderId() {
        return orderId;
    }

    public void setOrderId(String orderId) {
        this.orderId = orderId;
    }
}
