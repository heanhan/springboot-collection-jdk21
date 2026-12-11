package com.example.sharding.enums;

import lombok.Getter;

/**
 * 发票状态
 *
 * <p>与 {@link OrderStatus} 一样用字符串存储，便于在 ShardingSphere 打印的 Actual SQL 里直接看出改了哪条记录。
 */
@Getter
public enum InvoiceStatus {

    /**
     * 已申请，待开票
     */
    APPLYING("申请中"),

    /**
     * 已开具
     */
    ISSUED("已开具"),

    /**
     * 已作废
     */
    VOID("已作废");

    private final String description;

    InvoiceStatus(String description) {
        this.description = description;
    }
}
