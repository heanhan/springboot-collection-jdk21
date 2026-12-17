package com.example.ai.alibaba.hello.tool;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 订单查询工具（内存模拟数据，不连数据库）
 *
 * <p>方法上的 {@link Tool} 注解会被 Spring AI 解析为工具描述，
 * ChatClient 通过 {@code .tools(orderQueryTools)} 注册后，模型可自主决定是否调用。</p>
 */
@Component
public class OrderQueryTools {

    /**
     * 模拟订单库：订单号 -> 状态描述
     */
    private final Map<String, String> mockOrders = new HashMap<String, String>();

    public OrderQueryTools() {
        mockOrders.put("A1001", "已支付，等待仓库发货");
        mockOrders.put("A1002", "已发货，顺丰单号 SF123456789");
        mockOrders.put("A1003", "已签收，可申请售后");
    }

    /**
     * 根据订单号查询订单状态
     *
     * @param orderId 订单号
     * @return 订单状态描述
     */
    @Tool(name = "query_order_status", description = "根据订单号查询订单当前状态，订单号格式如 A1001")
    public String queryOrderStatus(@ToolParam(description = "要查询的订单号，例如 A1001") String orderId) {
        if (null == orderId || orderId.trim().isEmpty()) {
            return "未提供订单号，无法查询";
        }
        String status = mockOrders.get(orderId.trim());
        return null == status ? "未找到订单：" + orderId : "订单 " + orderId + " 当前状态：" + status;
    }
}
