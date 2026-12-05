package com.example.minio.service.impl;

import com.example.common.exceptins.BizException;
import com.example.minio.common.MinioErrorEnum;
import com.example.minio.config.MinioTutorialProperties;
import com.example.minio.service.MinioMetadataService;
import com.example.minio.util.ContentTypeUtils;
import com.example.minio.util.MinioExecution;
import com.example.minio.util.MinioObjectUtils;
import com.example.minio.util.StorageFormatUtils;
import com.example.minio.vo.StorageObjectVo;
import com.example.minio.vo.UploadResultVo;
import io.minio.CopyObjectArgs;
import io.minio.CopySource;
import io.minio.Directive;
import io.minio.GetObjectTagsArgs;
import io.minio.ListObjectsArgs;
import io.minio.MinioClient;
import io.minio.ObjectWriteResponse;
import io.minio.DeleteObjectTagsArgs;
import io.minio.Result;
import io.minio.SetObjectTagsArgs;
import io.minio.StatObjectArgs;
import io.minio.StatObjectResponse;
import io.minio.messages.Item;
import io.minio.messages.Tags;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 对象元数据实现。
 *
 * <p>注意：对象存储不是关系型数据库。元数据查询能力有限，若业务需要“按上传人 + 时间范围检索”，
 * 仍然要在 MySQL / PostgreSQL 建一张文件表，再把 {@code bucket + objectName} 存入表中。
 * 本接口演示的是对象自身携带的元数据。</p>
 */
@Slf4j
@Service
public class MinioMetadataServiceImpl implements MinioMetadataService {

    @Resource
    private MinioClient minioClient;

    @Resource
    private MinioTutorialProperties properties;

    @Override
    public Map<String, String> getUserMetadata(String bucket, String objectName) {
        StatObjectResponse stat = stat(bucket, objectName);
        return stat.userMetadata() == null ? Map.of() : stat.userMetadata();
    }

    @Override
    public UploadResultVo replaceUserMetadata(String bucket, String objectName, Map<String, String> metadata) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        String targetObject = MinioObjectUtils.requireObject(objectName);
        StatObjectResponse stat = stat(targetBucket, targetObject);
        Map<String, String> cleanMetadata = sanitize(metadata);

        ObjectWriteResponse response = MinioExecution.exec("覆盖对象元数据 " + targetObject,
                () -> minioClient.copyObject(CopyObjectArgs.builder()
                        .bucket(targetBucket)
                        .object(targetObject)
                        .source(CopySource.builder().bucket(targetBucket).object(targetObject).build())
                        .metadataDirective(Directive.REPLACE)
                        .userMetadata(cleanMetadata)
                        .headers(StringUtils.hasText(stat.contentType())
                                ? Map.of("Content-Type", stat.contentType())
                                : Map.of())
                        .build()));
        return new UploadResultVo(
                targetBucket,
                targetObject,
                MinioObjectUtils.safeFileName(targetObject),
                stat.size(),
                StorageFormatUtils.humanSize(stat.size()),
                stat.contentType(),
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
    public void setObjectTags(String bucket, String objectName, Map<String, String> tags) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        String targetObject = MinioObjectUtils.requireObject(objectName);
        MinioExecution.execVoid("设置对象标签 " + targetObject,
                () -> minioClient.setObjectTags(SetObjectTagsArgs.builder()
                        .bucket(targetBucket)
                        .object(targetObject)
                        .tags(Tags.newObjectTags(tags == null ? Map.of() : tags))
                        .build()));
    }

    @Override
    public Map<String, String> getObjectTags(String bucket, String objectName, String versionId) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        String targetObject = MinioObjectUtils.requireObject(objectName);
        GetObjectTagsArgs.Builder builder = GetObjectTagsArgs.builder().bucket(targetBucket).object(targetObject);
        if (StringUtils.hasText(versionId)) {
            builder.versionId(versionId);
        }
        Tags tags = MinioExecution.exec("查询对象标签 " + targetObject, () -> minioClient.getObjectTags(builder.build()));
        return tags == null || tags.get() == null ? Map.of() : tags.get();
    }

    @Override
    public void deleteObjectTags(String bucket, String objectName, String versionId) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        String targetObject = MinioObjectUtils.requireObject(objectName);
        DeleteObjectTagsArgs.Builder builder = DeleteObjectTagsArgs.builder().bucket(targetBucket).object(targetObject);
        if (StringUtils.hasText(versionId)) {
            builder.versionId(versionId);
        }
        MinioExecution.execVoid("删除对象标签 " + targetObject, () -> minioClient.deleteObjectTags(builder.build()));
    }

    @Override
    public List<StorageObjectVo> listVersions(String bucket, String objectName) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        String targetObject = MinioObjectUtils.requireObject(objectName);
        try {
            Iterable<Result<Item>> results = minioClient.listObjects(ListObjectsArgs.builder()
                    .bucket(targetBucket)
                    .prefix(targetObject)
                    .includeVersions(true)
                    .recursive(false)
                    .build());
            List<StorageObjectVo> versions = new ArrayList<>();
            for (Result<Item> result : results) {
                try {
                    Item item = result.get();
                    if (!targetObject.equals(item.objectName())) {
                        continue;
                    }
                    versions.add(new StorageObjectVo(
                            targetBucket,
                            item.objectName(),
                            MinioObjectUtils.safeFileName(item.objectName()),
                            MinioObjectUtils.extension(item.objectName()),
                            false,
                            item.size(),
                            StorageFormatUtils.humanSize(item.size()),
                            ContentTypeUtils.infer(item.objectName(), null),
                            item.etag(),
                            StorageFormatUtils.localDateTime(item.lastModified()),
                            item.versionId(),
                            item.isLatest(),
                            item.isDeleteMarker(),
                            item.storageClass(),
                            "/object/download?bucket=" + targetBucket + "&objectName=" + MinioObjectUtils.encodePath(item.objectName()),
                            "/object/preview?bucket=" + targetBucket + "&objectName=" + MinioObjectUtils.encodePath(item.objectName()),
                            properties.publicBaseUrl() + "/" + targetBucket + "/" + MinioObjectUtils.encodePath(item.objectName()),
                            item.userMetadata(),
                            Map.of()
                    ));
                } catch (Exception exception) {
                    throw MinioExecution.map("查询对象版本", exception);
                }
            }
            return versions;
        } catch (Exception exception) {
            if (exception instanceof BizException bizException) {
                throw bizException;
            }
            throw MinioExecution.map("查询对象版本", exception);
        }
    }

    /**
     * 获取对象状态。
     */
    private StatObjectResponse stat(String bucket, String objectName) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        String targetObject = MinioObjectUtils.requireObject(objectName);
        return MinioExecution.exec("查询对象信息 " + targetObject,
                () -> minioClient.statObject(StatObjectArgs.builder().bucket(targetBucket).object(targetObject).build()));
    }

    /**
     * 清理元数据 key/value。
     */
    private Map<String, String> sanitize(Map<String, String> metadata) {
        Map<String, String> result = new LinkedHashMap<>();
        if (metadata == null) {
            return result;
        }
        metadata.forEach((key, value) -> {
            if (!StringUtils.hasText(key) || !StringUtils.hasText(value)) {
                return;
            }
            result.put(key.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9-]", "-"), value.trim());
        });
        return result;
    }
}
