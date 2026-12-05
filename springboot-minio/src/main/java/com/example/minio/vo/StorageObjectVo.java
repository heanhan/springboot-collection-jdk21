package com.example.minio.vo;

import com.example.minio.util.MinioObjectUtils;
import com.example.minio.util.StorageFormatUtils;
import io.minio.messages.Item;

import java.util.Map;

/**
 * 对象存储文件视图对象。
 *
 * <p>这是本模块最常用的返回结构，既用于“文件列表”，也用于“文件详情”。学习者可以通过它理解 MinIO
 * 对象模型：MinIO 没有真正文件夹，所谓目录只是对象名中的前缀；列表时传入
 * {@code prefix} 和 {@code delimiter=/} 就能模拟文件浏览器。</p>
 *
 * @param bucket 桶名
 * @param objectName 完整对象名（key）
 * @param fileName 展示用文件名
 * @param extension 小写后缀
 * @param directory 是否目录占位对象
 * @param size 字节数
 * @param sizeReadable 可读大小
 * @param contentType MIME 类型，列表接口中不一定返回
 * @param etag 对象校验值，通常来自 MD5 或分片合并结果
 * @param lastModified 最后修改时间
 * @param versionId 版本 ID，开启版本控制后可用
 * @param latest 当前版本是否为最新版本
 * @param deleteMarker 是否为删除标记
 * @param storageClass 存储类别
 * @param downloadPath 本应用下载接口相对路径
 * @param previewPath 本应用在线预览接口相对路径
 * @param directUrl 匿名直链地址；仅当桶策略允许匿名读取时可访问
 * @param userMetadata 用户自定义元数据
 * @param tags 对象标签
 */
public record StorageObjectVo(
        String bucket,
        String objectName,
        String fileName,
        String extension,
        Boolean directory,
        Long size,
        String sizeReadable,
        String contentType,
        String etag,
        String lastModified,
        String versionId,
        Boolean latest,
        Boolean deleteMarker,
        String storageClass,
        String downloadPath,
        String previewPath,
        String directUrl,
        Map<String, String> userMetadata,
        Map<String, String> tags
) {

    /**
     * 从 MinIO listObjects 的 Item 创建视图。
     *
     * <p>列表 API 返回的对象信息比 statObject 少，所以 Content-Type 可能为空。为了预览体验，
     * 教程会根据文件后缀推断一个 Content-Type。</p>
     */
    public static StorageObjectVo fromItem(String bucket, String publicBaseUrl, Item item) {
        String objectName = MinioObjectUtils.normalize(item.objectName());
        String fileName = MinioObjectUtils.safeFileName(objectName);
        boolean directory = item.isDir() || objectName.endsWith("/");
        String encoded = MinioObjectUtils.encodePath(objectName);
        return new StorageObjectVo(
                bucket,
                objectName,
                fileName,
                MinioObjectUtils.extension(fileName),
                directory,
                item.size(),
                StorageFormatUtils.humanSize(item.size()),
                com.example.minio.util.ContentTypeUtils.infer(fileName, null),
                item.etag(),
                StorageFormatUtils.localDateTime(item.lastModified()),
                item.versionId(),
                item.isLatest(),
                item.isDeleteMarker(),
                item.storageClass(),
                "/object/download?bucket=" + bucket + "&objectName=" + encoded,
                "/object/preview?bucket=" + bucket + "&objectName=" + encoded,
                publicBaseUrl + "/" + bucket + "/" + encoded,
                item.userMetadata(),
                Map.of()
        );
    }
}
