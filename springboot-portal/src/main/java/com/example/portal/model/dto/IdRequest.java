package com.example.portal.model.dto;

import lombok.Data;

/**
 * 通用主键入参：用于删除等只依赖 id 的写操作。
 */
@Data
public class IdRequest {

    private Long id;
}
