package com.example.portal.model.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 单个被探测服务的健康状态。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ServiceHealth {

    private String name;

    private String type;

    private String status;

    private String detail;

    private long responseTime;
}
