package com.example.sharding.enums;

import lombok.Getter;

/**
 * 订单状态
 *
 * <p>分库分表下状态字段用字符串而不是数字：日志与 SQL 直观可读，学习阶段更容易观察路由结果。
 */
@Getter
public enum OrderStatus {

    /**
     * 已创建，未支付
     */
    CREATED("已创建"),

    /**
     * 已支付
     */
    PAID("已支付"),

    /**
     * 已取消
     */
    CANCELLED("已取消"),

    /**
     * 已完成
     */
    FINISHED("已完成");

    private final String description;

    OrderStatus(String description) {
        this.description = description;
    }
}
