package com.example.minio.service;

import com.example.minio.dto.TextUploadRequest;
import com.example.minio.vo.LocalFileVo;
import com.example.minio.vo.StorageObjectVo;
import com.example.minio.vo.TextPreviewVo;
import com.example.minio.vo.UploadResultVo;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 对象存储文件基础能力。
 *
 * <p>这是学习 MinIO 的核心：所有业务最终都会落到对象的增删改查和访问控制上。</p>
 */
public interface MinioObjectService {

    /**
     * 上传浏览器表单文件。
     *
     * @param file 上传文件
     * @param bucket 桶
     * @param prefix 对象目录前缀
     * @param objectName 指定完整对象名；为空则自动生成或保留原文件名
     * @param keepOriginalName true 表示保留清洗后的原始文件名，false 表示 UUID 命名
     * @param overwrite 是否覆盖
     * @param metadata 用户自定义元数据
     * @param tags 对象标签
     */
    UploadResultVo uploadMultipartFile(MultipartFile file,
                                       String bucket,
                                       String prefix,
                                       String objectName,
                                       boolean keepOriginalName,
                                       boolean overwrite,
                                       Map<String, String> metadata,
                                       Map<String, String> tags);

    /**
     * 上传文本内容。
     */
    UploadResultVo uploadText(TextUploadRequest request);

    /**
     * 上传内存字节数组。
     */
    UploadResultVo uploadBytes(String bucket,
                               String objectName,
                               byte[] bytes,
                               String contentType,
                               Map<String, String> metadata,
                               Map<String, String> tags);

    /**
     * 从服务器本地目录上传已有文件，适合报表、视频转码结果等场景。
     *
     * @param relativePath 相对于 {@code minio-tutorial.local-file-root} 的路径
     */
    UploadResultVo uploadLocalFile(String bucket, String objectName, String relativePath, boolean overwrite);

    /**
     * 使用输入流上传，演示未知大小对象如何分片。
     */
    UploadResultVo uploadStream(String bucket,
                                String objectName,
                                long size,
                                String contentType,
                                boolean unknownSize,
                                java.util.function.Supplier<java.io.InputStream> streamSupplier);

    /**
     * 批量上传多个文件。
     */
    List<UploadResultVo> uploadMultiple(MultipartFile[] files, String bucket, String prefix, boolean overwrite);

    /**
     * 列举对象。
     *
     * @param prefix 前缀
     * @param recursive true 递归列全部，false 只列当前目录层级
     * @param maxKeys 最大返回数
     */
    List<StorageObjectVo> listObjects(String bucket, String prefix, boolean recursive, int maxKeys);

    /**
     * 只列目录名，模拟文件管理器进入目录。
     */
    List<String> listFolders(String bucket, String prefix);

    /**
     * 获取对象详情。
     */
    StorageObjectVo statObject(String bucket, String objectName);

    /**
     * 判断对象是否存在。
     */
    boolean objectExists(String bucket, String objectName);

    /**
     * 下载文件到 HTTP 响应。
     *
     * @param inline true 为浏览器内联预览，false 为附件下载
     */
    void download(String bucket, String objectName, boolean inline, HttpServletResponse response);

    /**
     * 支持 HTTP Range 的下载，适合音视频拖动。
     */
    void downloadRange(String bucket, String objectName, String rangeHeader, boolean inline, HttpServletResponse response);

    /**
     * 预览文本内容。
     */
    TextPreviewVo previewText(String bucket, String objectName);

    /**
     * 下载到服务器本地目录。
     */
    LocalFileVo downloadToLocal(String bucket, String objectName, String relativeTargetPath);

    /**
     * 复制对象。
     */
    UploadResultVo copyObject(String sourceBucket, String sourceObject, String targetBucket, String targetObject, boolean overwrite);

    /**
     * 移动 / 重命名对象。
     */
    UploadResultVo moveObject(String sourceBucket, String sourceObject, String targetBucket, String targetObject, boolean overwrite);

    /**
     * 删除单个对象。
     */
    void deleteObject(String bucket, String objectName);

    /**
     * 批量删除对象。
     */
    int deleteObjects(String bucket, List<String> objectNames);

    /**
     * 删除某个前缀下所有对象。
     */
    int deletePrefix(String bucket, String prefix);

    /**
     * 把对象移动到回收站前缀。
     *
     * <p>对象存储没有“软删除”开关，业务系统常用做法是把对象移动到 {@code recycle/} 目录，并借助生命周期
     * 规则自动清理；恢复时再移动回原对象名。</p>
     */
    UploadResultVo moveToRecycle(String bucket, String objectName, boolean overwrite);

    /**
     * 从回收站前缀恢复对象。
     */
    UploadResultVo restoreFromRecycle(String bucket, String recycleObjectName, boolean overwrite);
}
