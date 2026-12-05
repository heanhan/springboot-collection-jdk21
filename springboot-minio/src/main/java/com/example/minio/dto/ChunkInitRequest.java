package com.example.minio.dto;

/**
 * 手工分片上传初始化请求。
 *
 * <p>学习重点：MinIO Java SDK 8.5.2 没有把 S3 原生 multipart upload 的每个分片 API 暴露为公开稳定接口，
 * 因此本教程用“每个分片先作为一个临时对象上传，最后调用 {@code composeObject} 合并”的方式模拟
 * 断点续传。这个思路在业务系统中非常常见，也能让学习者理解大文件分片为什么需要：</p>
 *
 * <ul>
 *     <li>网络中断后只传失败分片，不重传整个文件。</li>
 *     <li>前端可显示真实上传进度。</li>
 *     <li>服务端可先落临时对象，再合并成正式对象。</li>
 * </ul>
 *
 * @param bucket 目标桶，空则使用分片临时桶
 * @param fileName 最终文件名，例如 {@code videos/demo.mp4}
 * @param totalChunks 分片总数
 * @param contentType 最终文件 MIME 类型
 */
public record ChunkInitRequest(
        String bucket,
        String fileName,
        Integer totalChunks,
        String contentType
) {
}
