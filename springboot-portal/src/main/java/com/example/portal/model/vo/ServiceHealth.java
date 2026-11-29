package com.example.portal.model.vo;

public record ServiceHealth(
        String name,
        String type,
        String status,
        String detail,
        long responseTime
) {
}
