package com.example.minio.vo;

/**
 * 预签名 URL 返回。
 *
 * @param method HTTP 方法，GET 用于下载，PUT 用于上传
 * @param bucket 桶名
 * @param objectName 对象名
 * @param expiresSeconds 有效期秒数
 * @param url 临时访问地址
 * @param note 使用提示
 */
public record PresignedUrlVo(
        String method,
        String bucket,
        String objectName,
        Integer expiresSeconds,
        String url,
        String note
) {
}
