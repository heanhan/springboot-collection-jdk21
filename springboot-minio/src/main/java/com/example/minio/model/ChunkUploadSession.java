package com.example.minio.model;

import java.util.Map;

/**
 * 内存中的分片上传会话。
 *
 * <p>学习示例为了避免引入数据库，把会话放在 JVM 内存中。生产环境一定要改成 Redis 或数据库，原因：</p>
 * <ul>
 *     <li>应用重启后进度不能丢。</li>
 *     <li>多实例部署时，同一个会话可能打到不同 Pod。</li>
 *     <li>临时分片需要有定时清理任务。</li>
 *     <li>需要限制每个用户并发会话数和过期时间。</li>
 * </ul>
 *
 * @param sessionId 会话 ID
 * @param chunkBucket 分片桶
 * @param chunkPrefix 分片对象前缀
 * @param fileName 原始文件名
 * @param totalChunks 分片总数
 * @param contentType 最终文件类型
 * @param createdAt 创建时间
 * @param uploadedChunks 已上传分片序号与大小
 */
public record ChunkUploadSession(
        String sessionId,
        String chunkBucket,
        String chunkPrefix,
        String fileName,
        int totalChunks,
        String contentType,
        long createdAt,
        Map<Integer, Long> uploadedChunks
) {

    /**
     * 生成第 index 个分片的对象名。
     */
    public String chunkObjectName(int index) {
        return chunkPrefix + "/part-" + String.format("%05d", index);
    }
}
