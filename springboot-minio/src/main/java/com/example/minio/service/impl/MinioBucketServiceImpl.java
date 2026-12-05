package com.example.minio.service.impl;

import com.example.common.exceptins.BizException;
import com.example.minio.common.MinioErrorEnum;
import com.example.minio.config.MinioTutorialProperties;
import com.example.minio.service.MinioBucketService;
import com.example.minio.util.MinioExecution;
import com.example.minio.util.MinioObjectUtils;
import com.example.minio.util.StorageFormatUtils;
import com.example.minio.vo.BucketSummaryVo;
import com.example.minio.vo.StorageStatsVo;
import io.minio.BucketExistsArgs;
import io.minio.DeleteBucketPolicyArgs;
import io.minio.DeleteBucketTagsArgs;
import io.minio.GetBucketPolicyArgs;
import io.minio.GetBucketTagsArgs;
import io.minio.GetBucketVersioningArgs;
import io.minio.ListObjectsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.RemoveBucketArgs;
import io.minio.RemoveObjectsArgs;
import io.minio.Result;
import io.minio.SetBucketLifecycleArgs;
import io.minio.SetBucketPolicyArgs;
import io.minio.SetBucketTagsArgs;
import io.minio.SetBucketVersioningArgs;
import io.minio.messages.Bucket;
import io.minio.messages.DeleteError;
import io.minio.messages.DeleteObject;
import io.minio.messages.Expiration;
import io.minio.messages.Item;
import io.minio.messages.LifecycleConfiguration;
import io.minio.messages.LifecycleRule;
import io.minio.messages.Tags;
import io.minio.messages.VersioningConfiguration;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 桶管理实现。
 *
 * <p>这里刻意直接使用 {@link MinioClient}，因为学习 MinIO 最重要的是理解 SDK 的请求对象：
 * {@code BucketExistsArgs}、{@code MakeBucketArgs}、{@code SetBucketPolicyArgs} 等。</p>
 */
@Slf4j
@Service
public class MinioBucketServiceImpl implements MinioBucketService {

    @Resource
    private MinioClient minioClient;

    @Resource
    private MinioTutorialProperties properties;

    @Override
    public List<BucketSummaryVo> listBuckets() {
        List<Bucket> buckets = MinioExecution.exec("列举桶", minioClient::listBuckets);
        List<BucketSummaryVo> result = new ArrayList<>();
        for (Bucket bucket : buckets) {
            result.add(new BucketSummaryVo(bucket.name(), StorageFormatUtils.localDateTime(bucket.creationDate()), true));
        }
        return result;
    }

    @Override
    public BucketSummaryVo createBucket(String bucket, String region) {
        String bucketName = MinioObjectUtils.requireBucket(bucket);
        MinioExecution.execVoid("创建桶 " + bucketName, () -> {
            boolean exists = minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucketName).build());
            if (!exists) {
                MakeBucketArgs.Builder builder = MakeBucketArgs.builder().bucket(bucketName);
                if (StringUtils.hasText(region)) {
                    builder.region(region.trim());
                }
                minioClient.makeBucket(builder.build());
            }
        });
        return new BucketSummaryVo(bucketName, StorageFormatUtils.now(), true);
    }

    @Override
    public boolean exists(String bucket) {
        String bucketName = MinioObjectUtils.requireBucket(bucket);
        return MinioExecution.exec("判断桶是否存在 " + bucketName,
                () -> minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucketName).build()));
    }

    @Override
    public void deleteBucket(String bucket, boolean force) {
        String bucketName = MinioObjectUtils.requireBucket(bucket);
        if (!exists(bucketName)) {
            return;
        }
        if (force) {
            deleteAllObjects(bucketName);
        }
        MinioExecution.execVoid("删除桶 " + bucketName,
                () -> minioClient.removeBucket(RemoveBucketArgs.builder().bucket(bucketName).build()));
    }

    @Override
    public void setPublicRead(String bucket) {
        String bucketName = MinioObjectUtils.requireBucket(bucket);
        String policy = """
                {
                  "Version": "2012-10-17",
                  "Statement": [
                    {
                      "Sid": "MinioTutorialPublicRead",
                      "Effect": "Allow",
                      "Principal": {
                        "AWS": [
                          "*"
                        ]
                      },
                      "Action": [
                        "s3:GetObject"
                      ],
                      "Resource": [
                        "arn:aws:s3:::%s/*"
                      ]
                    }
                  ]
                }
                """.formatted(bucketName);
        MinioExecution.execVoid("设置公开只读策略 " + bucketName,
                () -> minioClient.setBucketPolicy(SetBucketPolicyArgs.builder().bucket(bucketName).config(policy).build()));
    }

    @Override
    public String getPolicy(String bucket) {
        String bucketName = MinioObjectUtils.requireBucket(bucket);
        try {
            return minioClient.getBucketPolicy(GetBucketPolicyArgs.builder().bucket(bucketName).build());
        } catch (Exception exception) {
            // 桶没有策略时 MinIO 可能返回 NoSuchBucketPolicy，对教程来说视为私有策略即可。
            String message = exception.getMessage() == null ? "" : exception.getMessage();
            if (message.contains("NoSuchBucketPolicy")) {
                return "";
            }
            throw MinioExecution.map("查询桶策略 " + bucketName, exception);
        }
    }

    @Override
    public void clearPolicy(String bucket) {
        String bucketName = MinioObjectUtils.requireBucket(bucket);
        MinioExecution.execVoid("删除桶策略 " + bucketName,
                () -> minioClient.deleteBucketPolicy(DeleteBucketPolicyArgs.builder().bucket(bucketName).build()));
    }

    @Override
    public void setVersioning(String bucket, boolean enabled) {
        String bucketName = MinioObjectUtils.requireBucket(bucket);
        VersioningConfiguration config = new VersioningConfiguration(
                enabled ? VersioningConfiguration.Status.ENABLED : VersioningConfiguration.Status.SUSPENDED,
                null
        );
        MinioExecution.execVoid((enabled ? "开启" : "暂停") + "版本控制 " + bucketName,
                () -> minioClient.setBucketVersioning(SetBucketVersioningArgs.builder().bucket(bucketName).config(config).build()));
    }

    @Override
    public String getVersioning(String bucket) {
        String bucketName = MinioObjectUtils.requireBucket(bucket);
        VersioningConfiguration config = MinioExecution.exec("查询版本控制 " + bucketName,
                () -> minioClient.getBucketVersioning(GetBucketVersioningArgs.builder().bucket(bucketName).build()));
        if (config == null || config.status() == null) {
            return "UNVERSIONED";
        }
        return config.status().name();
    }

    @Override
    public void setPrefixExpiration(String bucket, String prefix, int days) {
        String bucketName = MinioObjectUtils.requireBucket(bucket);
        if (days <= 0) {
            throw new BizException(MinioErrorEnum.STORAGE_ERROR.getResultCode(), "过期天数必须大于 0");
        }
        String normalizedPrefix = MinioObjectUtils.normalize(prefix);
        if (normalizedPrefix.isBlank()) {
            throw new BizException(MinioErrorEnum.OBJECT_NAME_INVALID.getResultCode(), "生命周期规则必须指定前缀");
        }

        // 教程示例：对象创建 days 天后过期。生产环境应同时考虑未完成分片清理。
        Expiration expiration = new Expiration((ZonedDateTime) null, days, null);
        LifecycleRule rule = new LifecycleRule(
                io.minio.messages.Status.ENABLED,
                new io.minio.messages.AbortIncompleteMultipartUpload(days),
                expiration,
                new io.minio.messages.RuleFilter(normalizedPrefix + "/"),
                "minio-tutorial-expire-" + normalizedPrefix.replaceAll("[^a-zA-Z0-9]", "-"),
                null,
                null,
                null
        );
        LifecycleConfiguration configuration = new LifecycleConfiguration(List.of(rule));
        MinioExecution.execVoid("设置生命周期 " + bucketName + "/" + normalizedPrefix,
                () -> minioClient.setBucketLifecycle(SetBucketLifecycleArgs.builder().bucket(bucketName).config(configuration).build()));
    }

    @Override
    public List<Map<String, Object>> listLifecycleRules(String bucket) {
        String bucketName = MinioObjectUtils.requireBucket(bucket);
        LifecycleConfiguration configuration = MinioExecution.exec("查询生命周期 " + bucketName,
                () -> minioClient.getBucketLifecycle(io.minio.GetBucketLifecycleArgs.builder().bucket(bucketName).build()));
        List<Map<String, Object>> rules = new ArrayList<>();
        if (configuration == null || configuration.rules() == null) {
            return rules;
        }
        for (LifecycleRule rule : configuration.rules()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", rule.id());
            item.put("status", rule.status() == null ? "" : rule.status().toString());
            item.put("prefix", rule.filter() == null ? "" : rule.filter().prefix());
            item.put("expirationDays", rule.expiration() == null ? null : rule.expiration().days());
            item.put("abortIncompleteDays", rule.abortIncompleteMultipartUpload() == null
                    ? null : rule.abortIncompleteMultipartUpload().daysAfterInitiation());
            rules.add(item);
        }
        return rules;
    }

    @Override
    public void deleteLifecycle(String bucket) {
        String bucketName = MinioObjectUtils.requireBucket(bucket);
        MinioExecution.execVoid("删除生命周期 " + bucketName,
                () -> minioClient.deleteBucketLifecycle(io.minio.DeleteBucketLifecycleArgs.builder().bucket(bucketName).build()));
    }

    @Override
    public void setTags(String bucket, Map<String, String> tags) {
        String bucketName = MinioObjectUtils.requireBucket(bucket);
        MinioExecution.execVoid("设置桶标签 " + bucketName,
                () -> minioClient.setBucketTags(SetBucketTagsArgs.builder().bucket(bucketName).tags(tags == null ? Map.of() : tags).build()));
    }

    @Override
    public Map<String, String> getTags(String bucket) {
        String bucketName = MinioObjectUtils.requireBucket(bucket);
        Tags tags = MinioExecution.exec("查询桶标签 " + bucketName,
                () -> minioClient.getBucketTags(GetBucketTagsArgs.builder().bucket(bucketName).build()));
        return tags == null || tags.get() == null ? Map.of() : tags.get();
    }

    @Override
    public void deleteTags(String bucket) {
        String bucketName = MinioObjectUtils.requireBucket(bucket);
        MinioExecution.execVoid("删除桶标签 " + bucketName,
                () -> minioClient.deleteBucketTags(DeleteBucketTagsArgs.builder().bucket(bucketName).build()));
    }

    @Override
    public List<BucketSummaryVo> ensureTutorialBuckets() {
        List<String> buckets = List.of(
                properties.defaultBucket(),
                properties.avatarBucket(),
                properties.documentBucket(),
                properties.publicBucket(),
                properties.tempBucket(),
                properties.exportBucket(),
                properties.chunkBucket()
        );
        List<BucketSummaryVo> result = new ArrayList<>();
        for (String bucket : buckets) {
            result.add(createBucket(bucket, null));
        }
        return result;
    }

    @Override
    public StorageStatsVo stats() {
        List<BucketSummaryVo> buckets = listBuckets();
        List<StorageStatsVo.BucketStatVo> bucketStats = new ArrayList<>();
        long objectCount = 0;
        long totalSize = 0;
        for (BucketSummaryVo bucket : buckets) {
            long bucketObjectCount = 0;
            long bucketSize = 0;
            Iterable<Result<Item>> results = MinioExecution.exec("统计桶对象 " + bucket.name(),
                    () -> minioClient.listObjects(ListObjectsArgs.builder().bucket(bucket.name()).recursive(true).build()));
            for (Result<Item> result : results) {
                try {
                    Item item = result.get();
                    if (item.isDir() || item.isDeleteMarker()) {
                        continue;
                    }
                    bucketObjectCount++;
                    bucketSize += item.size();
                } catch (Exception exception) {
                    throw MinioExecution.map("统计桶对象 " + bucket.name(), exception);
                }
            }
            objectCount += bucketObjectCount;
            totalSize += bucketSize;
            bucketStats.add(new StorageStatsVo.BucketStatVo(bucket.name(), bucketObjectCount, bucketSize,
                    StorageFormatUtils.humanSize(bucketSize)));
        }
        return new StorageStatsVo(buckets.size(), objectCount, totalSize, StorageFormatUtils.humanSize(totalSize), bucketStats);
    }

    /**
     * 删除桶内所有对象，包括版本对象和删除标记。
     *
     * <p>MinIO 删除非空桶会失败，所以必须先清空。生产环境如果要删除海量对象，应改成异步任务。</p>
     */
    private void deleteAllObjects(String bucketName) {
        Iterable<Result<Item>> results = MinioExecution.exec("列出桶内对象 " + bucketName,
                () -> minioClient.listObjects(ListObjectsArgs.builder()
                        .bucket(bucketName)
                        .recursive(true)
                        .includeVersions(true)
                        .build()));
        List<DeleteObject> objects = new ArrayList<>();
        for (Result<Item> result : results) {
            try {
                Item item = result.get();
                if (!StringUtils.hasText(item.objectName())) {
                    continue;
                }
                objects.add(new DeleteObject(item.objectName(), item.versionId()));
                if (objects.size() >= 1000) {
                    removeObjects(bucketName, new ArrayList<>(objects));
                    objects.clear();
                }
            } catch (Exception exception) {
                throw MinioExecution.map("列出桶内对象 " + bucketName, exception);
            }
        }
        if (!objects.isEmpty()) {
            removeObjects(bucketName, objects);
        }
    }

    /**
     * 批量删除并消费返回流，确保 SDK 真正发出请求。
     */
    private void removeObjects(String bucketName, List<DeleteObject> objects) {
        Iterable<Result<DeleteError>> errors = minioClient.removeObjects(RemoveObjectsArgs.builder()
                .bucket(bucketName)
                .objects(objects)
                .build());
        for (Result<DeleteError> result : errors) {
            try {
                DeleteError error = result.get();
                log.warn("批量删除对象出现错误: bucket={}, error={}", bucketName, error);
            } catch (Exception exception) {
                throw MinioExecution.map("批量删除对象 " + bucketName, exception);
            }
        }
    }
}
