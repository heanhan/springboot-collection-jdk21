package com.example.minio.vo;

import java.util.List;

/**
 * 存储统计信息。
 *
 * @param bucketCount 桶数量
 * @param objectCount 文件数量，目录占位对象不计入
 * @param totalSize 总字节数
 * @param totalSizeReadable 总可读大小
 * @param buckets 每个桶的统计
 */
public record StorageStatsVo(
        Integer bucketCount,
        Long objectCount,
        Long totalSize,
        String totalSizeReadable,
        List<BucketStatVo> buckets
) {

    /**
     * 单桶统计。
     *
     * @param bucket 桶名
     * @param objectCount 文件数量
     * @param totalSize 字节数
     * @param totalSizeReadable 可读大小
     */
    public record BucketStatVo(
            String bucket,
            Long objectCount,
            Long totalSize,
            String totalSizeReadable
    ) {
    }
}
