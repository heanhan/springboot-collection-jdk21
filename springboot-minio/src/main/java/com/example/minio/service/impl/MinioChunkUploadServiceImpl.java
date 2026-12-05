package com.example.minio.service.impl;

import com.example.common.exceptins.BizException;
import com.example.minio.common.MinioErrorEnum;
import com.example.minio.config.MinioTutorialProperties;
import com.example.minio.dto.ChunkInitRequest;
import com.example.minio.dto.ChunkMergeRequest;
import com.example.minio.model.ChunkUploadSession;
import com.example.minio.service.MinioBucketService;
import com.example.minio.service.MinioChunkUploadService;
import com.example.minio.util.ContentTypeUtils;
import com.example.minio.util.MinioExecution;
import com.example.minio.util.MinioObjectUtils;
import com.example.minio.util.StorageFormatUtils;
import com.example.minio.vo.UploadResultVo;
import io.minio.ComposeObjectArgs;
import io.minio.ComposeSource;
import io.minio.MinioClient;
import io.minio.ObjectWriteResponse;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.StatObjectArgs;
import io.minio.StatObjectResponse;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 分片上传实现。
 *
 * <p><b>为什么不用 SDK 原生 multipart upload 接口？</b></p>
 * <p>MinIO Java SDK 8.5.2 把 {@code putObject} 内部自动分片封装得很好，但没有把 S3 原生
 * “创建上传任务 / 上传单分片 / 完成上传”作为稳定公开 API 暴露出来。为了让教程不依赖内部类，
 * 这里采用官方公开的 {@code composeObject} 做最终合并：每个分片先作为独立对象上传，合并时按顺序拼接。</p>
 *
 * <p><b>合并约束</b>：除最后一片外，每个临时分片大小必须至少 5MiB，这也是前端切片时应该遵守的大小。</p>
 */
@Slf4j
@Service
public class MinioChunkUploadServiceImpl implements MinioChunkUploadService {

    private static final long MIN_PART_SIZE = 5L * 1024 * 1024;

    /**
     * 会话仓库。生产环境建议换成 Redis，并使用 Lua / 分布式锁保证并发安全。
     */
    private final Map<String, ChunkUploadSession> sessions = new ConcurrentHashMap<>();

    @Resource
    private MinioClient minioClient;

    @Resource
    private MinioBucketService bucketService;

    @Resource
    private MinioTutorialProperties properties;

    @Override
    public com.example.minio.vo.ChunkSessionVo init(ChunkInitRequest request) {
        if (request == null || !StringUtils.hasText(request.fileName())) {
            throw new BizException(MinioErrorEnum.PARAM_MISSING_FILE_NAME);
        }
        int totalChunks = request.totalChunks() == null ? 0 : request.totalChunks();
        if (totalChunks <= 0 || totalChunks > properties.maxChunkCount()) {
            throw new BizException(MinioErrorEnum.CHUNK_NOT_COMPLETE.getResultCode(),
                    "分片数必须在 1 到 " + properties.maxChunkCount() + " 之间");
        }
        String fileName = MinioObjectUtils.safeFileName(request.fileName());
        String chunkBucket = StringUtils.hasText(request.bucket()) ? request.bucket() : properties.chunkBucket();
        bucketService.createBucket(chunkBucket, null);
        String sessionId = UUID.randomUUID().toString().replace("-", "");
        String chunkPrefix = "chunk-" + sessionId;
        String contentType = ContentTypeUtils.infer(fileName, request.contentType());

        ChunkUploadSession session = new ChunkUploadSession(sessionId, chunkBucket, chunkPrefix, fileName,
                totalChunks, contentType, System.currentTimeMillis(), new ConcurrentHashMap<>());
        sessions.put(sessionId, session);
        return toVo(session);
    }

    @Override
    public com.example.minio.vo.ChunkSessionVo uploadChunk(String sessionId, int chunkIndex, MultipartFile chunk) {
        ChunkUploadSession session = requireSession(sessionId);
        if (chunk == null || chunk.isEmpty()) {
            throw new BizException(MinioErrorEnum.FILE_EMPTY.getResultCode(), "分片内容为空");
        }
        if (chunkIndex < 0 || chunkIndex >= session.totalChunks()) {
            throw new BizException(MinioErrorEnum.PARAM_ERROR.getResultCode(), "分片序号越界");
        }
        if (chunk.getSize() > properties.maxUploadSize()) {
            throw new BizException(MinioErrorEnum.FILE_TOO_LARGE.getResultCode(),
                    "单个分片超过限制: " + StorageFormatUtils.humanSize(properties.maxUploadSize()));
        }
        // MinIO compose 要求除最后一片外至少 5MiB；这里提前拦住，避免合并时才报错。
        if (chunkIndex < session.totalChunks() - 1 && chunk.getSize() < MIN_PART_SIZE) {
            throw new BizException(MinioErrorEnum.CHUNK_SIZE_INVALID.getResultCode(),
                    "非最后分片大小不能小于 5MiB，当前分片: " + StorageFormatUtils.humanSize(chunk.getSize()));
        }

        String objectName = session.chunkObjectName(chunkIndex);
        MinioExecution.execVoid("上传分片 " + objectName, () -> {
            try (InputStream inputStream = chunk.getInputStream()) {
                minioClient.putObject(PutObjectArgs.builder()
                        .bucket(session.chunkBucket())
                        .object(objectName)
                        .stream(inputStream, chunk.getSize(), Math.max(MIN_PART_SIZE, chunk.getSize()))
                        .contentType("application/octet-stream")
                        .userMetadata(Map.of("upload-session-id", sessionId, "chunk-index", String.valueOf(chunkIndex)))
                        .build());
            }
        });
        session.uploadedChunks().put(chunkIndex, chunk.getSize());
        return toVo(session);
    }

    @Override
    public com.example.minio.vo.ChunkSessionVo progress(String sessionId) {
        return toVo(requireSession(sessionId));
    }

    @Override
    public UploadResultVo merge(ChunkMergeRequest request) {
        if (request == null || !StringUtils.hasText(request.sessionId())) {
            throw new BizException(MinioErrorEnum.CHUNK_SESSION_NOT_FOUND);
        }
        ChunkUploadSession session = requireSession(request.sessionId());
        if (session.uploadedChunks().size() != session.totalChunks()) {
            throw new BizException(MinioErrorEnum.CHUNK_NOT_COMPLETE.getResultCode(),
                    "已上传 " + session.uploadedChunks().size() + "/" + session.totalChunks() + " 个分片");
        }

        List<ComposeSource> sources = new ArrayList<>();
        long totalSize = 0;
        for (int index = 0; index < session.totalChunks(); index++) {
            String objectName = session.chunkObjectName(index);
            StatObjectResponse stat = MinioExecution.exec("校验分片 " + objectName,
                    () -> minioClient.statObject(StatObjectArgs.builder()
                            .bucket(session.chunkBucket())
                            .object(objectName)
                            .build()));
            if (index < session.totalChunks() - 1 && stat.size() < MIN_PART_SIZE) {
                throw new BizException(MinioErrorEnum.CHUNK_SIZE_INVALID.getResultCode(),
                        "第 " + index + " 片大小不满足 MinIO 合并要求");
            }
            totalSize += stat.size();
            sources.add(ComposeSource.builder().bucket(session.chunkBucket()).object(objectName).build());
        }

        String targetBucket = StringUtils.hasText(request.targetBucket()) ? request.targetBucket() : properties.documentBucket();
        String targetObject = StringUtils.hasText(request.targetObjectName())
                ? MinioObjectUtils.requireObject(request.targetObjectName())
                : MinioObjectUtils.uniqueObjectName("chunk-merged", session.fileName());
        bucketService.createBucket(targetBucket, null);

        ObjectWriteResponse response = MinioExecution.exec("合并分片 " + session.fileName(),
                () -> minioClient.composeObject(ComposeObjectArgs.builder()
                        .bucket(targetBucket)
                        .object(targetObject)
                        .sources(sources)
                        .headers(StringUtils.hasText(session.contentType())
                                ? Map.of("Content-Type", session.contentType())
                                : Map.of())
                        .userMetadata(Map.of("merged-from", session.chunkPrefix()))
                        .build()));

        boolean deleteChunks = request.deleteChunksAfterMerge() == null || request.deleteChunksAfterMerge();
        if (deleteChunks) {
            cleanupChunks(session);
            sessions.remove(request.sessionId());
        }
        return new UploadResultVo(
                targetBucket,
                targetObject,
                session.fileName(),
                totalSize,
                StorageFormatUtils.humanSize(totalSize),
                session.contentType(),
                response.etag(),
                response.versionId(),
                properties.publicBaseUrl() + "/" + targetBucket + "/" + MinioObjectUtils.encodePath(targetObject),
                "/object/download?bucket=" + targetBucket + "&objectName=" + MinioObjectUtils.encodePath(targetObject),
                "/object/preview?bucket=" + targetBucket + "&objectName=" + MinioObjectUtils.encodePath(targetObject),
                "",
                ""
        );
    }

    @Override
    public void abort(String sessionId) {
        ChunkUploadSession session = requireSession(sessionId);
        cleanupChunks(session);
        sessions.remove(sessionId);
    }

    /**
     * 删除所有临时分片。
     */
    private void cleanupChunks(ChunkUploadSession session) {
        List<Integer> indexes = new ArrayList<>(session.uploadedChunks().keySet());
        indexes.sort(Comparator.naturalOrder());
        for (int index = 0; index < session.totalChunks(); index++) {
            String objectName = session.chunkObjectName(index);
            try {
                minioClient.removeObject(RemoveObjectArgs.builder()
                        .bucket(session.chunkBucket())
                        .object(objectName)
                        .build());
            } catch (Exception exception) {
                log.warn("清理分片失败，通常可忽略: object={}", objectName, exception);
            }
        }
    }

    /**
     * 获取会话。
     */
    private ChunkUploadSession requireSession(String sessionId) {
        ChunkUploadSession session = sessions.get(sessionId);
        if (session == null) {
            throw new BizException(MinioErrorEnum.CHUNK_SESSION_NOT_FOUND);
        }
        return session;
    }

    /**
     * 会话转视图。
     */
    private com.example.minio.vo.ChunkSessionVo toVo(ChunkUploadSession session) {
        List<Integer> uploaded = session.uploadedChunks().keySet().stream().sorted().toList();
        boolean complete = uploaded.size() == session.totalChunks();
        return new com.example.minio.vo.ChunkSessionVo(
                session.sessionId(),
                session.chunkBucket(),
                session.chunkPrefix(),
                session.fileName(),
                session.totalChunks(),
                Math.max(MIN_PART_SIZE, properties.chunkPartSize()),
                uploaded.size(),
                uploaded,
                complete,
                "/chunk/merge",
                "前端按 " + StorageFormatUtils.humanSize(Math.max(MIN_PART_SIZE, properties.chunkPartSize()))
                        + " 切片，除最后一片外不能小于 5MiB"
        );
    }

    /**
     * 把 IOException 转成 MinIO 业务异常。
     */
    private BizException mapIo(String action, IOException exception) {
        return MinioExecution.map(action, exception);
    }
}
