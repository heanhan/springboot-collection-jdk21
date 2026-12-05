package com.example.minio.service.impl;

import com.example.common.exceptins.BizException;
import com.example.minio.common.MinioErrorEnum;
import com.example.minio.config.MinioTutorialProperties;
import com.example.minio.dto.TextUploadRequest;
import com.example.minio.service.MinioBucketService;
import com.example.minio.service.MinioObjectService;
import com.example.minio.util.ContentTypeUtils;
import com.example.minio.util.MinioExecution;
import com.example.minio.util.MinioObjectUtils;
import com.example.minio.util.StorageFormatUtils;
import com.example.minio.vo.LocalFileVo;
import com.example.minio.vo.StorageObjectVo;
import com.example.minio.vo.TextPreviewVo;
import com.example.minio.vo.UploadResultVo;
import io.minio.ComposeObjectArgs;
import io.minio.ComposeSource;
import io.minio.CopyObjectArgs;
import io.minio.CopySource;
import io.minio.DownloadObjectArgs;
import io.minio.GetObjectArgs;
import io.minio.GetObjectResponse;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.ListObjectsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.ObjectWriteResponse;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.RemoveObjectsArgs;
import io.minio.BucketExistsArgs;
import io.minio.Result;
import io.minio.StatObjectArgs;
import io.minio.StatObjectResponse;
import io.minio.http.Method;
import io.minio.messages.DeleteError;
import io.minio.messages.DeleteObject;
import io.minio.messages.Item;
import jakarta.annotation.Resource;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 对象基础能力实现。
 *
 * <p>实现中反复出现的学习点：</p>
 * <ul>
 *     <li>MinIO 的 {@code objectName} 是完整 key，不是本地文件路径。</li>
 *     <li>上传时已知大小可用 {@code objectSize + partSize}，未知大小用 {@code -1} 让 SDK 自动缓冲分片。</li>
 *     <li>下载返回的是输入流，服务端应流式转发，不要把大文件读进 byte[]。</li>
 *     <li>“目录”只是前缀约定，不存在真正 mkdir。</li>
 * </ul>
 */
@Slf4j
@Service
public class MinioObjectServiceImpl implements MinioObjectService {

    private static final long MIN_MULTIPART_SIZE = 5L * 1024 * 1024;
    private static final int BUFFER_SIZE = 8192;

    @Resource
    private MinioClient minioClient;

    @Resource
    private MinioBucketService bucketService;

    @Resource
    private MinioTutorialProperties properties;

    @Override
    public UploadResultVo uploadMultipartFile(MultipartFile file,
                                              String bucket,
                                              String prefix,
                                              String objectName,
                                              boolean keepOriginalName,
                                              boolean overwrite,
                                              Map<String, String> metadata,
                                              Map<String, String> tags) {
        if (file == null || file.isEmpty()) {
            throw new BizException(MinioErrorEnum.FILE_EMPTY);
        }
        if (file.getSize() > properties.maxUploadSize()) {
            throw new BizException(MinioErrorEnum.FILE_TOO_LARGE.getResultCode(),
                    "文件大小 " + StorageFormatUtils.humanSize(file.getSize()) + " 超过限制 "
                            + StorageFormatUtils.humanSize(properties.maxUploadSize()));
        }
        String originalFilename = MinioObjectUtils.safeFileName(file.getOriginalFilename());
        MinioObjectUtils.requireAllowedExtension(properties.allowedExtensions(), originalFilename);

        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        String targetObject;
        if (StringUtils.hasText(objectName)) {
            targetObject = MinioObjectUtils.requireObject(objectName);
        } else if (keepOriginalName) {
            targetObject = MinioObjectUtils.keepObjectName(prefix, originalFilename);
        } else {
            targetObject = MinioObjectUtils.uniqueObjectName(prefix, originalFilename);
        }

        ensureBucket(targetBucket);
        requireWritable(targetBucket, targetObject, overwrite);

        String contentType = ContentTypeUtils.infer(originalFilename, file.getContentType());
        PutObjectArgs.Builder builder = PutObjectArgs.builder()
                .bucket(targetBucket)
                .object(targetObject)
                .contentType(contentType)
                .userMetadata(sanitizeMetadata(metadata));
        if (tags != null && !tags.isEmpty()) {
            builder.tags(tags);
        }

        ObjectWriteResponse response = MinioExecution.exec("上传文件 " + targetObject, () -> {
            try (InputStream inputStream = file.getInputStream()) {
                return minioClient.putObject(builder.stream(inputStream, file.getSize(), partSize(file.getSize())).build());
            }
        });
        return buildUploadResult(targetBucket, targetObject, originalFilename, file.getSize(), contentType, response);
    }

    @Override
    public UploadResultVo uploadText(TextUploadRequest request) {
        if (request == null || !StringUtils.hasText(request.content())) {
            throw new BizException(MinioErrorEnum.FILE_EMPTY.getResultCode(), "文本内容不能为空");
        }
        String fileName = StringUtils.hasText(request.fileName()) ? request.fileName() : "notes/note-" + System.currentTimeMillis() + ".txt";
        MinioObjectUtils.requireAllowedExtension(properties.allowedExtensions(), fileName);
        String bucket = StringUtils.hasText(request.bucket()) ? request.bucket() : properties.defaultBucket();
        String object = MinioObjectUtils.requireObject(fileName);
        ensureBucket(bucket);
        requireWritable(bucket, object, Boolean.TRUE.equals(request.overwrite()));
        byte[] bytes = request.content().getBytes(StandardCharsets.UTF_8);
        String contentType = ContentTypeUtils.infer(object, request.contentType());
        return uploadBytes(bucket, object, bytes, contentType, request.metadata(), request.tags());
    }

    @Override
    public UploadResultVo uploadBytes(String bucket,
                                      String objectName,
                                      byte[] bytes,
                                      String contentType,
                                      Map<String, String> metadata,
                                      Map<String, String> tags) {
        if (bytes == null || bytes.length == 0) {
            throw new BizException(MinioErrorEnum.FILE_EMPTY);
        }
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        String targetObject = MinioObjectUtils.requireObject(objectName);
        ensureBucket(targetBucket);
        requireWritable(targetBucket, targetObject, true);
        String resolvedType = StringUtils.hasText(contentType) ? contentType : ContentTypeUtils.infer(targetObject, null);

        PutObjectArgs.Builder builder = PutObjectArgs.builder()
                .bucket(targetBucket)
                .object(targetObject)
                .contentType(resolvedType)
                .userMetadata(sanitizeMetadata(metadata));
        if (tags != null && !tags.isEmpty()) {
            builder.tags(tags);
        }
        ObjectWriteResponse response = MinioExecution.exec("上传字节对象 " + targetObject, () -> {
            try (InputStream inputStream = new ByteArrayInputStream(bytes)) {
                return minioClient.putObject(builder.stream(inputStream, bytes.length, partSize(bytes.length)).build());
            }
        });
        return buildUploadResult(targetBucket, targetObject, MinioObjectUtils.safeFileName(targetObject),
                (long) bytes.length, resolvedType, response);
    }

    @Override
    public UploadResultVo uploadLocalFile(String bucket, String objectName, String relativePath, boolean overwrite) {
        Path root = createDirectory(properties.localFileRoot(), "本地上传源目录");
        Path file = resolveInside(root, relativePath);
        if (!Files.exists(file) || Files.isDirectory(file)) {
            throw new BizException(MinioErrorEnum.LOCAL_PATH_INVALID.getResultCode(),
                    "本地文件不存在: " + file);
        }
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.documentBucket();
        String targetObject = StringUtils.hasText(objectName)
                ? MinioObjectUtils.requireObject(objectName)
                : MinioObjectUtils.keepObjectName("local-imports", file.getFileName().toString());
        ensureBucket(targetBucket);
        requireWritable(targetBucket, targetObject, overwrite);
        long size = fileSize(file);
        String contentType = ContentTypeUtils.infer(file.toString(), null);

        ObjectWriteResponse response = MinioExecution.exec("上传服务器本地文件 " + file,
                () -> minioClient.uploadObject(io.minio.UploadObjectArgs.builder()
                        .bucket(targetBucket)
                        .object(targetObject)
                        .filename(file.toString())
                        .contentType(contentType)
                        .build()));
        return buildUploadResult(targetBucket, targetObject, file.getFileName().toString(), size, contentType, response);
    }

    @Override
    public UploadResultVo uploadStream(String bucket,
                                       String objectName,
                                       long size,
                                       String contentType,
                                       boolean unknownSize,
                                       java.util.function.Supplier<InputStream> streamSupplier) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        String targetObject = MinioObjectUtils.requireObject(objectName);
        ensureBucket(targetBucket);
        requireWritable(targetBucket, targetObject, true);
        String resolvedType = StringUtils.hasText(contentType) ? contentType : ContentTypeUtils.infer(targetObject, null);
        long partSize = Math.max(MIN_MULTIPART_SIZE, properties.chunkPartSize());
        long objectSize = unknownSize ? -1 : size;

        ObjectWriteResponse response = MinioExecution.exec("流式上传 " + targetObject, () -> {
            try (InputStream inputStream = streamSupplier.get()) {
                if (inputStream == null) {
                    throw new BizException(MinioErrorEnum.FILE_EMPTY);
                }
                return minioClient.putObject(PutObjectArgs.builder()
                        .bucket(targetBucket)
                        .object(targetObject)
                        .stream(inputStream, objectSize, partSize)
                        .contentType(resolvedType)
                        .build());
            }
        });
        return buildUploadResult(targetBucket, targetObject, MinioObjectUtils.safeFileName(targetObject),
                objectSize >= 0 ? objectSize : size, resolvedType, response);
    }

    @Override
    public List<UploadResultVo> uploadMultiple(MultipartFile[] files, String bucket, String prefix, boolean overwrite) {
        if (files == null || files.length == 0) {
            throw new BizException(MinioErrorEnum.FILE_EMPTY);
        }
        List<UploadResultVo> result = new ArrayList<>();
        for (MultipartFile file : files) {
            result.add(uploadMultipartFile(file, bucket, prefix, null, false, overwrite, Map.of(), Map.of()));
        }
        return result;
    }

    @Override
    public List<StorageObjectVo> listObjects(String bucket, String prefix, boolean recursive, int maxKeys) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        bucketService.createBucket(targetBucket, null);
        String normalizedPrefix = MinioObjectUtils.normalize(prefix);
        int limit = maxKeys <= 0 ? 100 : maxKeys;
        ListObjectsArgs.Builder builder = ListObjectsArgs.builder()
                .bucket(targetBucket)
                .prefix(normalizedPrefix)
                .recursive(recursive)
                .maxKeys(Math.min(limit, 1000))
                .includeUserMetadata(true);
        if (!recursive) {
            builder.delimiter("/");
        }
        Iterable<Result<Item>> results = MinioExecution.exec("列出对象 " + targetBucket + "/" + normalizedPrefix,
                () -> minioClient.listObjects(builder.build()));
        List<StorageObjectVo> list = new ArrayList<>();
        for (Result<Item> result : results) {
            try {
                Item item = result.get();
                if (!StringUtils.hasText(item.objectName())) {
                    continue;
                }
                list.add(StorageObjectVo.fromItem(targetBucket, properties.publicBaseUrl(), item));
                if (list.size() >= limit) {
                    break;
                }
            } catch (Exception exception) {
                throw MinioExecution.map("列出对象 " + targetBucket, exception);
            }
        }
        return list;
    }

    @Override
    public List<String> listFolders(String bucket, String prefix) {
        List<StorageObjectVo> objects = listObjects(bucket, prefix, false, 1000);
        List<String> folders = new ArrayList<>();
        String normalizedPrefix = MinioObjectUtils.normalize(prefix);
        for (StorageObjectVo object : objects) {
            if (Boolean.TRUE.equals(object.directory())) {
                folders.add(object.objectName());
            } else {
                String path = object.objectName();
                if (StringUtils.hasText(normalizedPrefix) && path.startsWith(normalizedPrefix + "/")) {
                    path = path.substring(normalizedPrefix.length() + 1);
                }
                int slash = path.indexOf('/');
                if (slash > 0) {
                    folders.add(MinioObjectUtils.joinPath(normalizedPrefix, path.substring(0, slash)));
                }
            }
        }
        return folders.stream().distinct().sorted().toList();
    }

    @Override
    public StorageObjectVo statObject(String bucket, String objectName) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        String targetObject = MinioObjectUtils.requireObject(objectName);
        StatObjectResponse stat = MinioExecution.exec("查询对象信息 " + targetObject,
                () -> minioClient.statObject(StatObjectArgs.builder().bucket(targetBucket).object(targetObject).build()));
        Map<String, String> tags = minioClient == null ? Map.of() : getObjectTags(targetBucket, targetObject, stat.versionId());
        return new StorageObjectVo(
                targetBucket,
                targetObject,
                MinioObjectUtils.safeFileName(targetObject),
                MinioObjectUtils.extension(targetObject),
                false,
                stat.size(),
                StorageFormatUtils.humanSize(stat.size()),
                stat.contentType(),
                stat.etag(),
                StorageFormatUtils.localDateTime(stat.lastModified()),
                stat.versionId(),
                null,
                stat.deleteMarker(),
                null,
                "/object/download?bucket=" + targetBucket + "&objectName=" + MinioObjectUtils.encodePath(targetObject),
                "/object/preview?bucket=" + targetBucket + "&objectName=" + MinioObjectUtils.encodePath(targetObject),
                properties.publicBaseUrl() + "/" + targetBucket + "/" + MinioObjectUtils.encodePath(targetObject),
                stat.userMetadata(),
                tags
        );
    }

    @Override
    public boolean objectExists(String bucket, String objectName) {
        try {
            String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
            String targetObject = MinioObjectUtils.requireObject(objectName);
            minioClient.statObject(StatObjectArgs.builder().bucket(targetBucket).object(targetObject).build());
            return true;
        } catch (Exception exception) {
            String message = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
            if (message.contains("NoSuchKey") || message.contains("NoSuchObject") || message.contains("Not Found")) {
                return false;
            }
            throw MinioExecution.map("判断对象是否存在", exception);
        }
    }

    @Override
    public void download(String bucket, String objectName, boolean inline, HttpServletResponse response) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        String targetObject = MinioObjectUtils.requireObject(objectName);
        StatObjectResponse stat = statOrThrow(targetBucket, targetObject);
        writeDownloadHeaders(response, targetObject, stat, inline, stat.size(), false);

        try (GetObjectResponse objectResponse = minioClient.getObject(GetObjectArgs.builder()
                .bucket(targetBucket)
                .object(targetObject)
                .build());
             ServletOutputStream outputStream = response.getOutputStream()) {
            copy(objectResponse, outputStream);
            outputStream.flush();
        } catch (Exception exception) {
            throw MinioExecution.map("下载对象 " + targetObject, exception);
        }
    }

    @Override
    public void downloadRange(String bucket, String objectName, String rangeHeader, boolean inline, HttpServletResponse response) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        String targetObject = MinioObjectUtils.requireObject(objectName);
        StatObjectResponse stat = statOrThrow(targetBucket, targetObject);
        if (!StringUtils.hasText(rangeHeader)) {
            download(targetBucket, targetObject, inline, response);
            return;
        }

        RangeSpec range = parseRange(rangeHeader, stat.size());
        if (range == null) {
            response.setStatus(HttpServletResponse.SC_REQUESTED_RANGE_NOT_SATISFIABLE);
            response.setHeader("Content-Range", "bytes */" + stat.size());
            return;
        }
        response.setStatus(HttpServletResponse.SC_PARTIAL_CONTENT);
        response.setHeader("Content-Range", "bytes " + range.start() + "-" + range.end() + "/" + stat.size());
        writeDownloadHeaders(response, targetObject, stat, inline, range.length(), true);

        try (GetObjectResponse objectResponse = minioClient.getObject(GetObjectArgs.builder()
                .bucket(targetBucket)
                .object(targetObject)
                .offset(range.start())
                .length(range.length())
                .build());
             ServletOutputStream outputStream = response.getOutputStream()) {
            copy(objectResponse, outputStream);
            outputStream.flush();
        } catch (Exception exception) {
            throw MinioExecution.map("范围下载对象 " + targetObject, exception);
        }
    }

    @Override
    public TextPreviewVo previewText(String bucket, String objectName) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        String targetObject = MinioObjectUtils.requireObject(objectName);
        StatObjectResponse stat = statOrThrow(targetBucket, targetObject);
        long limit = properties.maxTextPreviewBytes();
        long readLength = Math.min(stat.size(), Math.max(limit, 0));
        try (GetObjectResponse objectResponse = minioClient.getObject(GetObjectArgs.builder()
                .bucket(targetBucket)
                .object(targetObject)
                .offset(0L)
                .length(readLength)
                .build())) {
            byte[] bytes = objectResponse.readNBytes((int) Math.min(readLength, Integer.MAX_VALUE));
            String content = new String(bytes, StandardCharsets.UTF_8);
            boolean truncated = stat.size() > bytes.length;
            return new TextPreviewVo(targetBucket, targetObject, MinioObjectUtils.safeFileName(targetObject),
                    content, stat.size(), (long) bytes.length, truncated, "UTF-8");
        } catch (Exception exception) {
            throw MinioExecution.map("预览文本 " + targetObject, exception);
        }
    }

    @Override
    public LocalFileVo downloadToLocal(String bucket, String objectName, String relativeTargetPath) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        String targetObject = MinioObjectUtils.requireObject(objectName);
        Path root = createDirectory(properties.downloadRoot(), "本地下载目录");
        String safeName = StringUtils.hasText(relativeTargetPath)
                ? relativeTargetPath
                : targetBucket + "/" + targetObject;
        Path localPath = resolveInside(root, safeName);
        try {
            Files.createDirectories(localPath.getParent());
            minioClient.downloadObject(DownloadObjectArgs.builder()
                    .bucket(targetBucket)
                    .object(targetObject)
                    .filename(localPath.toString())
                    .overwrite(true)
                    .build());
            long size = fileSize(localPath);
            return new LocalFileVo(targetBucket, targetObject, localPath.toString(), size, StorageFormatUtils.humanSize(size),
                    "对象已下载到应用运行机器本地目录，适合后续本地批处理场景");
        } catch (Exception exception) {
            throw MinioExecution.map("下载对象到本地 " + targetObject, exception);
        }
    }

    @Override
    public UploadResultVo copyObject(String sourceBucket,
                                     String sourceObject,
                                     String targetBucket,
                                     String targetObject,
                                     boolean overwrite) {
        String source = StringUtils.hasText(sourceBucket) ? sourceBucket : properties.defaultBucket();
        String targetB = StringUtils.hasText(targetBucket) ? targetBucket : source;
        String sourceKey = MinioObjectUtils.requireObject(sourceObject);
        String targetKey = StringUtils.hasText(targetObject)
                ? MinioObjectUtils.requireObject(targetObject)
                : sourceKey;
        ensureBucket(targetB);
        requireWritable(targetB, targetKey, overwrite);
        StatObjectResponse stat = statOrThrow(source, sourceKey);

        ObjectWriteResponse response = MinioExecution.exec("复制对象 " + sourceKey + " -> " + targetKey,
                () -> minioClient.copyObject(CopyObjectArgs.builder()
                        .bucket(targetB)
                        .object(targetKey)
                        .source(CopySource.builder().bucket(source).object(sourceKey).build())
                        .headers(StringUtils.hasText(stat.contentType())
                                ? Map.of("Content-Type", stat.contentType())
                                : Map.of())
                        .build()));
        return buildUploadResult(targetB, targetKey, MinioObjectUtils.safeFileName(targetKey), stat.size(),
                stat.contentType(), response);
    }

    @Override
    public UploadResultVo moveObject(String sourceBucket,
                                     String sourceObject,
                                     String targetBucket,
                                     String targetObject,
                                     boolean overwrite) {
        String source = StringUtils.hasText(sourceBucket) ? sourceBucket : properties.defaultBucket();
        String targetB = StringUtils.hasText(targetBucket) ? targetBucket : source;
        String sourceKey = MinioObjectUtils.requireObject(sourceObject);
        String targetKey = StringUtils.hasText(targetObject)
                ? MinioObjectUtils.requireObject(targetObject)
                : sourceKey;
        UploadResultVo copied = copyObject(source, sourceKey, targetB, targetKey, overwrite);
        if (!source.equals(targetB) || !sourceKey.equals(targetKey)) {
            deleteObject(source, sourceKey);
        }
        return copied;
    }

    @Override
    public void deleteObject(String bucket, String objectName) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        String targetObject = MinioObjectUtils.requireObject(objectName);
        MinioExecution.execVoid("删除对象 " + targetObject,
                () -> minioClient.removeObject(RemoveObjectArgs.builder().bucket(targetBucket).object(targetObject).build()));
    }

    @Override
    public int deleteObjects(String bucket, List<String> objectNames) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        if (objectNames == null || objectNames.isEmpty()) {
            return 0;
        }
        List<DeleteObject> deletes = objectNames.stream()
                .map(MinioObjectUtils::requireObject)
                .map(DeleteObject::new)
                .toList();
        Iterable<Result<DeleteError>> errors = MinioExecution.exec("批量删除对象",
                () -> minioClient.removeObjects(RemoveObjectsArgs.builder().bucket(targetBucket).objects(deletes).build()));
        int count = 0;
        for (Result<DeleteError> result : errors) {
            try {
                DeleteError error = result.get();
                log.warn("批量删除对象错误: {}", error);
                count++;
            } catch (Exception exception) {
                throw MinioExecution.map("批量删除对象", exception);
            }
        }
        return objectNames.size() - count;
    }

    @Override
    public int deletePrefix(String bucket, String prefix) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        String normalizedPrefix = MinioObjectUtils.normalize(prefix);
        if (!StringUtils.hasText(normalizedPrefix)) {
            throw new BizException(MinioErrorEnum.OBJECT_NAME_INVALID.getResultCode(), "删除目录必须指定前缀");
        }
        List<StorageObjectVo> files = listObjects(targetBucket, normalizedPrefix, true, 1000);
        List<String> objectNames = files.stream()
                .filter(item -> !Boolean.TRUE.equals(item.directory()))
                .map(StorageObjectVo::objectName)
                .toList();
        int deleted = 0;
        for (String objectName : objectNames) {
            deleteObject(targetBucket, objectName);
            deleted++;
        }
        return deleted;
    }

    /**
     * 将对象移动到回收站。
     *
     * <p>MinIO 本身不会自动保存“回收站”，这里用“移动到固定前缀”来模拟软删除。原始对象名经过 URL 编码
     * 放进文件名中，这样恢复时可以还原出原来的层级路径。</p>
     */
    @Override
    public UploadResultVo moveToRecycle(String bucket, String objectName, boolean overwrite) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        String sourceKey = MinioObjectUtils.requireObject(objectName);
        String date = java.time.LocalDate.now().toString();
        String encoded = URLEncoder.encode(sourceKey, StandardCharsets.UTF_8);
        String recycleKey = "recycle/" + date + "/" + encoded;
        UploadResultVo copied = copyObject(targetBucket, sourceKey, targetBucket, recycleKey, overwrite);
        deleteObject(targetBucket, sourceKey);
        return copied;
    }

    /**
     * 从回收站恢复对象。
     *
     * <p>回收站对象名的最后一段是原对象名的 URL 编码；恢复时把它解码成原路径，再复制回去并删除回收对象。</p>
     */
    @Override
    public UploadResultVo restoreFromRecycle(String bucket, String recycleObjectName, boolean overwrite) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.defaultBucket();
        String recycleKey = MinioObjectUtils.requireObject(recycleObjectName);
        if (!recycleKey.startsWith("recycle/")) {
            throw new BizException(MinioErrorEnum.OBJECT_NAME_INVALID.getResultCode(), "对象不在 recycle/ 回收站前缀下");
        }
        String encoded = recycleKey.substring(recycleKey.lastIndexOf('/') + 1);
        if (!StringUtils.hasText(encoded)) {
            throw new BizException(MinioErrorEnum.OBJECT_NAME_INVALID.getResultCode(), "回收站对象名无法解析原始路径");
        }
        String originalKey = MinioObjectUtils.requireObject(URLDecoder.decode(encoded, StandardCharsets.UTF_8));
        UploadResultVo restored = copyObject(targetBucket, recycleKey, targetBucket, originalKey, overwrite);
        deleteObject(targetBucket, recycleKey);
        return restored;
    }

    /**
     * 获取对象信息，不存在时抛业务异常。
     */
    private StatObjectResponse statOrThrow(String bucket, String objectName) {
        try {
            return minioClient.statObject(StatObjectArgs.builder().bucket(bucket).object(objectName).build());
        } catch (Exception exception) {
            throw MinioExecution.map("查询对象信息 " + objectName, exception);
        }
    }

    /**
     * 查询对象标签。单独抽出来是为了避免列表接口每个文件都额外请求标签，详情接口再按需查询。
     */
    private Map<String, String> getObjectTags(String bucket, String objectName, String versionId) {
        try {
            io.minio.GetObjectTagsArgs.Builder builder = io.minio.GetObjectTagsArgs.builder().bucket(bucket).object(objectName);
            if (StringUtils.hasText(versionId)) {
                builder.versionId(versionId);
            }
            io.minio.messages.Tags tags = minioClient.getObjectTags(builder.build());
            return tags == null || tags.get() == null ? Map.of() : tags.get();
        } catch (Exception exception) {
            log.warn("查询对象标签失败: bucket={}, object={}", bucket, objectName, exception);
            return Map.of();
        }
    }

    /**
     * 确保桶存在。教程接口尽量幂等，学习者不需要先手动建桶。
     */
    private void ensureBucket(String bucket) {
        if (!bucketService.exists(bucket)) {
            MinioExecution.execVoid("自动创建桶 " + bucket,
                    () -> minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build()));
        }
    }

    /**
     * 同名对象保护。生产系统常见做法是默认不允许覆盖，覆盖必须由调用方显式声明。
     */
    private void requireWritable(String bucket, String objectName, boolean overwrite) {
        if (overwrite) {
            return;
        }
        if (objectExists(bucket, objectName)) {
            throw new BizException(MinioErrorEnum.OBJECT_EXISTS.getResultCode(),
                    "对象已存在: " + bucket + "/" + objectName + "，如需覆盖请传 overwrite=true");
        }
    }

    /**
     * 计算合法 partSize。MinIO multipart 最小 5MiB；小文件传 -1 时 SDK 会内部处理。
     */
    private long partSize(long size) {
        long configured = Math.max(MIN_MULTIPART_SIZE, properties.chunkPartSize());
        return size <= 0 ? configured : Math.max(MIN_MULTIPART_SIZE, Math.min(configured, size));
    }

    /**
     * 清理用户自定义元数据，避免非法字符导致 S3 请求头不合法。
     */
    private Map<String, String> sanitizeMetadata(Map<String, String> metadata) {
        Map<String, String> clean = new LinkedHashMap<>();
        if (metadata == null) {
            return clean;
        }
        metadata.forEach((key, value) -> {
            if (!StringUtils.hasText(key) || !StringUtils.hasText(value)) {
                return;
            }
            String cleanKey = key.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9-]", "-");
            if (!cleanKey.isBlank()) {
                clean.put(cleanKey, value.trim());
            }
        });
        return clean;
    }

    /**
     * 构造上传成功后的统一视图。
     */
    private UploadResultVo buildUploadResult(String bucket,
                                             String objectName,
                                             String originalFilename,
                                             Long size,
                                             String contentType,
                                             ObjectWriteResponse response) {
        String encoded = MinioObjectUtils.encodePath(objectName);
        String directUrl = properties.publicBaseUrl() + "/" + bucket + "/" + encoded;
        String presignedUrl = presignGet(bucket, objectName, properties.presignDefaultSeconds());
        return new UploadResultVo(
                bucket,
                objectName,
                originalFilename,
                size,
                StorageFormatUtils.humanSize(size),
                contentType,
                response == null ? "" : response.etag(),
                response == null ? "" : response.versionId(),
                directUrl,
                "/object/download?bucket=" + bucket + "&objectName=" + encoded,
                "/object/preview?bucket=" + bucket + "&objectName=" + encoded,
                presignedUrl,
                contentType != null && contentType.startsWith("image/")
                        ? "/image/thumb?bucket=" + bucket + "&objectName=" + encoded + "&size=" + properties.thumbnailSize()
                        : ""
        );
    }

    /**
     * 生成临时下载地址，上传后直接返回给前端预览，减少一次接口调用。
     */
    private String presignGet(String bucket, String objectName, int expiry) {
        return MinioExecution.exec("生成下载地址 " + objectName,
                () -> minioClient.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                        .method(Method.GET)
                        .bucket(bucket)
                        .object(objectName)
                        .expiry(Math.max(1, Math.min(expiry, properties.presignMaxSeconds())))
                        .build()));
    }

    /**
     * 写文件下载响应头。
     */
    private void writeDownloadHeaders(HttpServletResponse response,
                                      String objectName,
                                      StatObjectResponse stat,
                                      boolean inline,
                                      long contentLength,
                                      boolean partial) {
        String fileName = MinioObjectUtils.safeFileName(objectName);
        String contentType = StringUtils.hasText(stat.contentType()) ? stat.contentType() : ContentTypeUtils.infer(fileName, null);
        if (!inline && !ContentTypeUtils.inlineFriendly(contentType)) {
            contentType = "application/octet-stream";
        }
        response.reset();
        response.setCharacterEncoding("UTF-8");
        response.setContentType(contentType);
        response.setContentLengthLong(contentLength);
        response.setHeader("Accept-Ranges", "bytes");
        response.setHeader("Last-Modified", stat.lastModified().format(
                java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME));
        response.setHeader("ETag", "\"" + stat.etag() + "\"");
        response.setHeader("Content-Disposition", MinioObjectUtils.contentDisposition(inline ? "inline" : "attachment", fileName));
        if (partial) {
            response.setStatus(HttpServletResponse.SC_PARTIAL_CONTENT);
        }
    }

    /**
     * 流式拷贝，避免大文件一次性进入内存。
     */
    private void copy(InputStream inputStream, ServletOutputStream outputStream) throws IOException {
        try (BufferedInputStream bufferedInputStream = new BufferedInputStream(inputStream)) {
            byte[] buffer = new byte[BUFFER_SIZE];
            int len;
            while ((len = bufferedInputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, len);
            }
        }
    }

    /**
     * 解析 Range 请求头。
     */
    private RangeSpec parseRange(String rangeHeader, long total) {
        if (!rangeHeader.startsWith("bytes=")) {
            return null;
        }
        String first = rangeHeader.substring("bytes=".length()).split(",")[0].trim();
        String[] parts = first.split("-", -1);
        if (parts.length != 2) {
            return null;
        }
        long start;
        long end;
        try {
            if (parts[0].isBlank()) {
                long suffix = Long.parseLong(parts[1]);
                start = Math.max(0, total - suffix);
                end = total - 1;
            } else {
                start = Long.parseLong(parts[0]);
                end = parts[1].isBlank() ? total - 1 : Long.parseLong(parts[1]);
            }
        } catch (NumberFormatException exception) {
            return null;
        }
        if (start < 0 || start >= total || end < start) {
            return null;
        }
        end = Math.min(end, total - 1);
        return new RangeSpec(start, end);
    }

    /**
     * 范围对象。
     */
    private record RangeSpec(long start, long end) {
        long length() {
            return end - start + 1;
        }
    }

    /**
     * 创建本地目录并返回绝对路径。
     */
    private Path createDirectory(String path, String label) {
        try {
            Path root = Paths.get(path).toAbsolutePath().normalize();
            Files.createDirectories(root);
            return root;
        } catch (IOException exception) {
            throw new BizException(MinioErrorEnum.LOCAL_PATH_INVALID.getResultCode(), label + "创建失败: " + exception.getMessage());
        }
    }

    /**
     * 将用户传入的相对路径限制在指定根目录内，避免读取任意本地文件。
     */
    private Path resolveInside(Path root, String relativePath) {
        Path path = root.resolve(relativePath == null ? "" : relativePath).normalize();
        if (!path.startsWith(root)) {
            throw new BizException(MinioErrorEnum.LOCAL_PATH_INVALID.getResultCode(), "本地路径越界: " + relativePath);
        }
        return path;
    }

    /**
     * 读取文件大小。
     */
    private long fileSize(Path path) {
        try {
            return Files.size(path);
        } catch (IOException exception) {
            return 0;
        }
    }
}
