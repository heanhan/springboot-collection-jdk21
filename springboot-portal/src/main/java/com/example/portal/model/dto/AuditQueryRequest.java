package com.example.portal.model.dto;

import lombok.Data;

/**
 * 操作日志查询入参。
 */
@Data
public class AuditQueryRequest {

    private long page = 1;

    private long size = 10;

    private String module;

    private String action;
}
