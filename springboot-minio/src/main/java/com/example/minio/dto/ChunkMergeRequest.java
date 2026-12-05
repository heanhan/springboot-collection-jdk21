package com.example.minio.dto;

/**
 * 分片合并请求。
 *
 * @param sessionId 分片会话 ID
 * @param targetBucket 合并后的目标桶，空则使用初始化时的桶
 * @param targetObjectName 合并后的正式对象名，空则使用初始化时的文件名
 * @param deleteChunksAfterMerge 合并成功后是否删除临时分片，教程默认 true
 */
public record ChunkMergeRequest(
        String sessionId,
        String targetBucket,
        String targetObjectName,
        Boolean deleteChunksAfterMerge
) {
}
