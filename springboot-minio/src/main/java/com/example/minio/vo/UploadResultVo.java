package com.example.minio.vo;

/**
 * 上传成功后的统一返回。
 *
 * <p>业务系统上传文件时，后端不应该只返回“成功”。前端通常需要：</p>
 * <ul>
 *     <li>{@code objectName}：保存到业务表中的对象 key。</li>
 *     <li>{@code sizeReadable}：给用户展示文件大小。</li>
 *     <li>{@code downloadPath}：走后端鉴权下载。</li>
 *     <li>{@code previewPath}：走后端在线预览。</li>
 *     <li>{@code directUrl}：如果桶是公开的，可直接给 {@code <img>} 或页面引用。</li>
 *     <li>{@code presignedUrl}：私有桶临时分享。</li>
 * </ul>
 *
 * @param bucket 桶名
 * @param objectName 对象名
 * @param originalFilename 客户端原始文件名
 * @param size 字节数
 * @param sizeReadable 可读大小
 * @param contentType MIME 类型
 * @param etag MinIO 返回的对象校验值
 * @param versionId 版本 ID，开启版本控制时非空
 * @param directUrl 匿名直链地址
 * @param downloadPath 后端下载路径
 * @param previewPath 后端预览路径
 * @param presignedUrl 临时下载地址
 * @param thumbnailPath 缩略图路径，仅图片场景返回
 */
public record UploadResultVo(
        String bucket,
        String objectName,
        String originalFilename,
        Long size,
        String sizeReadable,
        String contentType,
        String etag,
        String versionId,
        String directUrl,
        String downloadPath,
        String previewPath,
        String presignedUrl,
        String thumbnailPath
) {
}
