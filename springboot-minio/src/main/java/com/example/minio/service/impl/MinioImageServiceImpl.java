package com.example.minio.service.impl;

import com.example.common.exceptins.BizException;
import com.example.minio.common.MinioErrorEnum;
import com.example.minio.config.MinioTutorialProperties;
import com.example.minio.service.MinioBucketService;
import com.example.minio.service.MinioImageService;
import com.example.minio.service.MinioObjectService;
import com.example.minio.util.MinioObjectUtils;
import com.example.minio.vo.UploadResultVo;
import io.minio.GetObjectArgs;
import io.minio.GetObjectResponse;
import io.minio.MinioClient;
import jakarta.annotation.Resource;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;

/**
 * 图片上传与缩略图实现。
 *
 * <p>生产系统通常不会每次列表都现场缩图，而是上传时异步生成缩略图并保存。本示例同时提供两种方式：</p>
 * <ul>
 *     <li>上传头像时同步保存原图 + 缩略图，便于理解最终对象命名。</li>
 *     <li>临时读取原图并输出缩略图，便于理解流式预览。</li>
 * </ul>
 */
@Slf4j
@Service
public class MinioImageServiceImpl implements MinioImageService {

    @Resource
    private MinioObjectService objectService;

    @Resource
    private MinioBucketService bucketService;

    @Resource
    private MinioTutorialProperties properties;

    @Resource
    private MinioClient minioClient;

    @Override
    public UploadResultVo uploadAvatar(MultipartFile file, String userId, String bucket, boolean makePublic) {
        validateImage(file);
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.avatarBucket();
        String safeUser = MinioObjectUtils.safeFileName(StringUtils.hasText(userId) ? userId : "anonymous");
        String extension = MinioObjectUtils.extension(file.getOriginalFilename());
        String prefix = "avatars/" + safeUser;
        String objectName = prefix + "/avatar." + extension;

        if (makePublic) {
            bucketService.setPublicRead(targetBucket);
        }
        UploadResultVo original = objectService.uploadMultipartFile(
                file, targetBucket, prefix, objectName, false, true,
                Map.of("biz", "avatar", "owner", safeUser), Map.of("type", "avatar"));

        // 生成并上传固定尺寸缩略图。生产环境建议交给 MQ 或线程池异步做，这里为了教学同步执行。
        try {
            byte[] thumbnailBytes = buildThumbnail(file.getBytes(), properties.thumbnailSize(), extension);
            String thumbnailObject = prefix + "/avatar-thumb-" + properties.thumbnailSize() + "." + extension;
            objectService.uploadBytes(targetBucket, thumbnailObject, thumbnailBytes,
                    "png".equalsIgnoreCase(extension) ? "image/png" : "image/jpeg",
                    Map.of("biz", "avatar-thumb", "owner", safeUser), Map.of("type", "avatar-thumb"));
            return new UploadResultVo(
                    original.bucket(),
                    original.objectName(),
                    original.originalFilename(),
                    original.size(),
                    original.sizeReadable(),
                    original.contentType(),
                    original.etag(),
                    original.versionId(),
                    original.directUrl(),
                    original.downloadPath(),
                    original.previewPath(),
                    original.presignedUrl(),
                    "/image/thumb?bucket=" + targetBucket + "&objectName=" + MinioObjectUtils.encodePath(objectName)
                            + "&size=" + properties.thumbnailSize()
            );
        } catch (IOException exception) {
            throw new BizException(MinioErrorEnum.THUMBNAIL_FAILED.getResultCode(),
                    "头像缩略图生成失败: " + exception.getMessage());
        }
    }

    @Override
    public UploadResultVo uploadImage(MultipartFile file, String bucket, String prefix) {
        validateImage(file);
        return objectService.uploadMultipartFile(file, StringUtils.hasText(bucket) ? bucket : properties.publicBucket(),
                StringUtils.hasText(prefix) ? prefix : "images", null, false, false,
                Map.of("biz", "image"), Map.of("type", "image"));
    }

    @Override
    public void streamThumbnail(String bucket, String objectName, Integer size, HttpServletResponse response) {
        String targetBucket = StringUtils.hasText(bucket) ? bucket : properties.avatarBucket();
        String targetObject = MinioObjectUtils.requireObject(objectName);
        int targetSize = size == null || size <= 0 ? properties.thumbnailSize() : Math.min(size, 1024);
        byte[] sourceBytes = readObjectBytes(targetBucket, targetObject);
        try {
            String extension = MinioObjectUtils.extension(targetObject);
            byte[] thumbnailBytes = buildThumbnail(sourceBytes, targetSize, extension);
            response.reset();
            response.setContentType("png".equalsIgnoreCase(extension) ? "image/png" : "image/jpeg");
            response.setContentLengthLong(thumbnailBytes.length);
            response.setHeader("Cache-Control", "max-age=3600");
            try (ServletOutputStream outputStream = response.getOutputStream()) {
                outputStream.write(thumbnailBytes);
                outputStream.flush();
            }
        } catch (IOException exception) {
            throw new BizException(MinioErrorEnum.THUMBNAIL_FAILED.getResultCode(),
                    "缩略图流式输出失败: " + exception.getMessage());
        }
    }

    /**
     * 校验图片格式与大小。
     */
    private void validateImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(MinioErrorEnum.FILE_EMPTY);
        }
        String fileName = MinioObjectUtils.safeFileName(file.getOriginalFilename());
        MinioObjectUtils.requireAllowedExtension(properties.allowedImageExtensions(), fileName);
        if (file.getSize() > properties.maxUploadSize()) {
            throw new BizException(MinioErrorEnum.FILE_TOO_LARGE);
        }
        String contentType = file.getContentType();
        if (contentType != null && !contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
            throw new BizException(MinioErrorEnum.IMAGE_INVALID.getResultCode(), "上传文件不是图片类型");
        }
    }

    /**
     * 从 MinIO 读取对象字节，仅用于图片等中小文件。
     */
    private byte[] readObjectBytes(String bucket, String objectName) {
        try (GetObjectResponse response = minioClient.getObject(GetObjectArgs.builder()
                .bucket(bucket)
                .object(objectName)
                .build())) {
            return response.readAllBytes();
        } catch (Exception exception) {
            throw com.example.minio.util.MinioExecution.map("读取图片对象 " + objectName, exception);
        }
    }

    /**
     * 生成缩略图。
     *
     * <p>采用中心裁剪成正方形，再缩放到目标尺寸。这样头像不会出现拉伸变形。输出格式尽量沿用原图：</p>
     * <ul>
     *     <li>PNG：保留透明背景。</li>
     *     <li>其他：输出 JPEG，背景填白色。</li>
     * </ul>
     */
    private byte[] buildThumbnail(byte[] sourceBytes, int targetSize, String sourceExtension) throws IOException {
        BufferedImage source = ImageIO.read(new java.io.ByteArrayInputStream(sourceBytes));
        if (source == null) {
            throw new BizException(MinioErrorEnum.IMAGE_INVALID.getResultCode(), "无法识别图片内容");
        }
        int side = Math.min(source.getWidth(), source.getHeight());
        int x = (source.getWidth() - side) / 2;
        int y = (source.getHeight() - side) / 2;
        BufferedImage cropped = source.getSubimage(x, y, side, side);

        boolean outputPng = "png".equalsIgnoreCase(sourceExtension);
        int imageType = outputPng ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        BufferedImage thumbnail = new BufferedImage(targetSize, targetSize, imageType);
        Graphics2D graphics = thumbnail.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (!outputPng) {
                graphics.setColor(java.awt.Color.WHITE);
                graphics.fillRect(0, 0, targetSize, targetSize);
            }
            graphics.drawImage(cropped, 0, 0, targetSize, targetSize, null);
        } finally {
            graphics.dispose();
        }

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        String format = outputPng ? "png" : "jpg";
        boolean written = ImageIO.write(thumbnail, format, outputStream);
        if (!written) {
            throw new BizException(MinioErrorEnum.THUMBNAIL_FAILED.getResultCode(), "ImageIO 无法写出 " + format + " 图片");
        }
        return outputStream.toByteArray();
    }
}
