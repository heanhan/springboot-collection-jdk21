package com.example.minio.service;

import com.example.minio.dto.ChunkInitRequest;
import com.example.minio.dto.ChunkMergeRequest;
import com.example.minio.vo.ChunkSessionVo;
import com.example.minio.vo.UploadResultVo;
import org.springframework.web.multipart.MultipartFile;

/**
 * 大文件分片上传 / 断点续传服务。
 *
 * <p>这是对象存储教程里非常关键但很多示例缺失的部分。本实现采用“分片临时对象 + composeObject 合并”
 * 的公开 SDK 能力，便于学习者观察每一步对 MinIO 对象的影响。</p>
 */
public interface MinioChunkUploadService {

    /**
     * 初始化上传会话。
     */
    ChunkSessionVo init(ChunkInitRequest request);

    /**
     * 上传一个分片。
     *
     * @param sessionId 会话 ID
     * @param chunkIndex 分片下标，从 0 开始
     * @param chunk 分片内容
     */
    ChunkSessionVo uploadChunk(String sessionId, int chunkIndex, MultipartFile chunk);

    /**
     * 查询进度。
     */
    ChunkSessionVo progress(String sessionId);

    /**
     * 合并分片。
     */
    UploadResultVo merge(ChunkMergeRequest request);

    /**
     * 放弃会话并清理临时分片。
     */
    void abort(String sessionId);
}
