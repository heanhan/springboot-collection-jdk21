package com.example.minio.vo;

import java.util.List;

/**
 * 分片上传会话视图。
 *
 * @param sessionId 会话 ID，后续上传和合并都凭它
 * @param chunkBucket 临时分片所在桶
 * @param chunkPrefix 临时分片目录前缀
 * @param fileName 原始文件名
 * @param totalChunks 分片总数
 * @param partSize 期望分片大小（字节）
 * @param uploadedChunks 已上传分片数量
 * @param uploadedIndexes 已上传分片序号
 * @param complete 是否全部上传完成
 * @param mergePath 合并接口示例路径
 * @param note 学习提示
 */
public record ChunkSessionVo(
        String sessionId,
        String chunkBucket,
        String chunkPrefix,
        String fileName,
        Integer totalChunks,
        Long partSize,
        Integer uploadedChunks,
        List<Integer> uploadedIndexes,
        Boolean complete,
        String mergePath,
        String note
) {
}
