package com.example.minio.service.impl;

import com.example.common.exceptins.BizException;
import com.example.minio.common.MinioErrorEnum;
import com.example.minio.config.MinioTutorialProperties;
import com.example.minio.service.MinioAccessService;
import com.example.minio.util.MinioExecution;
import com.example.minio.util.MinioObjectUtils;
import com.example.minio.vo.PresignedFormVo;
import com.example.minio.vo.PresignedUrlVo;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.PostPolicy;
import io.minio.http.Method;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.ZonedDateTime;
import java.util.Map;

/**
 * 访问凭证服务实现。
 *
 * <p>预签名 URL 的本质是把一次正常 S3 请求需要的签名参数放进 query string。它有时效，适合分享；
 * 但不要把有效期设置过长，否则相当于临时公开文件。</p>
 */
@Slf4j
@Service
public class MinioAccessServiceImpl implements MinioAccessService {

    @Resource
    private MinioClient minioClient;

    @Resource
    private MinioTutorialProperties properties;

    @Override
    public PresignedUrlVo presignGet(String bucket, String objectName, Integer expiresSeconds) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        String targetObject = MinioObjectUtils.requireObject(objectName);
        int expiry = resolveExpiry(expiresSeconds);
        String url = MinioExecution.exec("生成 GET 预签名 URL " + targetObject,
                () -> minioClient.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                        .method(Method.GET)
                        .bucket(targetBucket)
                        .object(targetObject)
                        .expiry(expiry)
                        .build()));
        return new PresignedUrlVo("GET", targetBucket, targetObject, expiry, url,
                "可直接放入浏览器地址栏、<img src> 或下载链接；过期后返回 403");
    }

    @Override
    public PresignedUrlVo presignPut(String bucket, String objectName, Integer expiresSeconds) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.chunkBucket();
        String targetObject = MinioObjectUtils.requireObject(objectName);
        int expiry = resolveExpiry(expiresSeconds);
        String url = MinioExecution.exec("生成 PUT 预签名 URL " + targetObject,
                () -> minioClient.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                        .method(Method.PUT)
                        .bucket(targetBucket)
                        .object(targetObject)
                        .expiry(expiry)
                        .build()));
        return new PresignedUrlVo("PUT", targetBucket, targetObject, expiry, url,
                "客户端可用 curl -T local-file '<url>' 或 fetch PUT 直传 MinIO，无需经过后端");
    }

    @Override
    public PresignedFormVo presignForm(String bucket, String objectName, Integer expiresMinutes) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.chunkBucket();
        String targetObject = StringUtils.hasText(objectName)
                ? MinioObjectUtils.requireObject(objectName)
                : MinioObjectUtils.uniqueObjectName("browser-direct", "upload.bin");
        int minutes = expiresMinutes == null || expiresMinutes <= 0 ? 15 : Math.min(expiresMinutes, 7 * 24 * 60);
        ZonedDateTime expiry = ZonedDateTime.now().plusMinutes(minutes);
        PostPolicy policy = new PostPolicy(targetBucket, expiry);
        policy.addEqualsCondition("key", targetObject);
        policy.addContentLengthRangeCondition(0, properties.maxUploadSize());
        Map<String, String> fields = MinioExecution.exec("生成表单直传签名 " + targetObject,
                () -> minioClient.getPresignedPostFormData(policy));
        return new PresignedFormVo(properties.publicBaseUrl(), fields, targetBucket, targetObject,
                "前端将 action 作为 form 的提交地址，并把 fields 全部放入 FormData，再追加 file 字段即可直传 MinIO");
    }

    @Override
    public String directUrl(String bucket, String objectName) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        String targetObject = MinioObjectUtils.requireObject(objectName);
        return properties.publicBaseUrl() + "/" + targetBucket + "/" + MinioObjectUtils.encodePath(targetObject);
    }

    /**
     * 校验预签名有效期，避免超过 MinIO 允许上限。
     */
    private int resolveExpiry(Integer expiresSeconds) {
        int expiry = expiresSeconds == null || expiresSeconds <= 0 ? properties.presignDefaultSeconds() : expiresSeconds;
        if (expiry > properties.presignMaxSeconds()) {
            throw new BizException(MinioErrorEnum.PRESIGN_EXPIRE_INVALID.getResultCode(),
                    "有效期不能超过 " + properties.presignMaxSeconds() + " 秒");
        }
        return expiry;
    }
}
