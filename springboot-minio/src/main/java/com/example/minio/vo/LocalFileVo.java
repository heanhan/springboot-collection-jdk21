package com.example.minio.vo;

/**
 * MinIO 对象下载到服务器本地后的结果。
 *
 * @param bucket 源桶
 * @param objectName 源对象
 * @param localPath 服务器本地绝对路径
 * @param size 文件字节数
 * @param sizeReadable 可读大小
 * @param note 说明
 */
public record LocalFileVo(
        String bucket,
        String objectName,
        String localPath,
        Long size,
        String sizeReadable,
        String note
) {
}
