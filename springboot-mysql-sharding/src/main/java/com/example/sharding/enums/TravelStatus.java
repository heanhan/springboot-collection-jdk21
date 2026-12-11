package com.example.sharding.enums;

import lombok.Getter;

/**
 * 线路上架状态
 */
@Getter
public enum TravelStatus {

    /**
     * 在售
     */
    ON_SALE("在售"),

    /**
     * 已下架
     */
    OFF_SALE("已下架");

    private final String description;

    TravelStatus(String description) {
        this.description = description;
    }
}
