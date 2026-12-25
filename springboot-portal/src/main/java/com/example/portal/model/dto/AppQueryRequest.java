package com.example.portal.model.dto;

import lombok.Data;

/**
 * 门户应用列表查询入参。
 */
@Data
public class AppQueryRequest {

    private String keyword;

    private String category;
}
