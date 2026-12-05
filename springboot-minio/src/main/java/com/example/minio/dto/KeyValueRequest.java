package com.example.minio.dto;

import java.util.Map;

/**
 * 通用键值对请求体。
 *
 * <p>用于对象标签、桶标签、用户自定义元数据等场景。单独建模而不是直接接收裸 {@code Map}，
 * 有利于 Knife4j 文档中展示字段含义，也便于后续增加校验注解。</p>
 *
 * @param values 键值对内容
 */
public record KeyValueRequest(Map<String, String> values) {
}
