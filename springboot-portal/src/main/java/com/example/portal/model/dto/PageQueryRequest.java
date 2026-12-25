package com.example.portal.model.dto;

import lombok.Data;

/**
 * 通用分页查询入参：分页 + 关键字 + 状态，避免在 GET 上堆叠多个查询参数。
 */
@Data
public class PageQueryRequest {

    private long page = 1;

    private long size = 10;

    private String keyword;

    private Integer status;
}
