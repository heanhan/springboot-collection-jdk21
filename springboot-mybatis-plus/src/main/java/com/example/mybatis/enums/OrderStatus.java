package com.example.mybatis.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

/**
 * 订单状态枚举。
 */
@Getter
public enum OrderStatus {

    UNPAID(0, "待支付"),
    PAID(1, "已支付"),
    SHIPPED(2, "已发货"),
    COMPLETED(3, "已完成"),
    CANCELLED(4, "已取消");

    @EnumValue
    private final Integer code;

    private final String label;

    OrderStatus(Integer code, String label) {
        this.code = code;
        this.label = label;
    }

    @JsonValue
    public Integer getCode() {
        return code;
    }
}
