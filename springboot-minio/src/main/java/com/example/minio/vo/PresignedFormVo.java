package com.example.minio.vo;

import java.util.Map;

/**
 * 浏览器表单直传所需的签名参数。
 *
 * <p>返回给前端后，前端可以构造 {@code FormData} 并直接 POST 到 MinIO，不必把文件流经 Spring Boot
 * 服务器。这样大文件上传不会占用应用服务器带宽和内存。</p>
 *
 * @param action 表单提交地址
 * @param fields 必须作为 form-data 一起提交的字段
 * @param bucket 目标桶
 * @param objectName 目标对象名
 * @param note 使用说明
 */
public record PresignedFormVo(
        String action,
        Map<String, String> fields,
        String bucket,
        String objectName,
        String note
) {
}
