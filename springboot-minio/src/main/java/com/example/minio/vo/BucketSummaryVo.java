package com.example.minio.vo;

/**
 * 桶摘要信息。
 *
 * @param name 桶名
 * @param creationDate 创建时间，本地格式化字符串
 * @param exists 当前接口调用时是否存在
 */
public record BucketSummaryVo(
        String name,
        String creationDate,
        Boolean exists
) {
}
