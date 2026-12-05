package com.example.minio.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * MinIO 学习模块自身的配置项。
 *
 * <p><b>为什么已经有 {@code minio.*}，还要增加 {@code minio-tutorial.*}？</b></p>
 * <ul>
 *     <li>{@code minio.url / accessKey / secretKey / bucketName} 是公共 starter 创建
 *         {@code MinioClient} 所需的基础连接信息。</li>
 *     <li>{@code minio-tutorial.*} 是“教程示例应用”的业务配置：各场景桶、上传大小限制、
 *         分片大小、允许文件类型、本机示例目录等。</li>
 *     <li>把学习示例配置和 SDK 连接配置分开，可以避免为了演示功能污染公共 starter 配置。</li>
 * </ul>
 *
 * <p>本类使用 {@code @ConfigurationProperties} 的构造器绑定，因此不需要 {@code @Value("${...}")}。
 * 配置文件中的值必须是实际字面量，符合仓库约定。</p>
 *
 * @param publicBaseUrl             浏览器访问 MinIO 的地址。若生产环境前面还有 Nginx / CDN，
 *                                  预签名 URL 和匿名直链应改为公网可访问地址
 * @param defaultBucket             默认业务桶
 * @param avatarBucket              头像桶
 * @param documentBucket            文档附件桶
 * @param publicBucket              公共静态资源桶
 * @param tempBucket                临时文件桶
 * @param exportBucket              导出文件桶
 * @param chunkBucket               分片上传临时桶
 * @param localFileRoot             服务端本地“已有文件目录”，用于演示从服务器本地文件上传到 MinIO
 * @param downloadRoot              服务端本地下载目录，用于演示从 MinIO 下载到服务器本地
 * @param maxUploadSize             单个上传接口允许的最大字节数
 * @param chunkPartSize             手工分片上传中，非最后一片的期望字节数，必须至少 5MiB
 * @param maxChunkCount             一次分片合并允许的最大分片数，MinIO 限制最多 10000 片，教程保守限制
 * @param presignDefaultSeconds     预签名 URL 默认有效秒数
 * @param presignMaxSeconds         预签名 URL 最大有效秒数，MinIO 通常上限为 7 天
 * @param maxTextPreviewBytes       文本预览最大返回字节数，防止大文本占满内存
 * @param thumbnailSize             头像缩略图默认边长
 * @param allowedExtensions         允许上传的业务后缀
 * @param allowedImageExtensions    允许上传为头像/图片的后缀
 */
@ConfigurationProperties(prefix = "minio-tutorial")
public record MinioTutorialProperties(
        String publicBaseUrl,
        String defaultBucket,
        String avatarBucket,
        String documentBucket,
        String publicBucket,
        String tempBucket,
        String exportBucket,
        String chunkBucket,
        String localFileRoot,
        String downloadRoot,
        long maxUploadSize,
        long chunkPartSize,
        int maxChunkCount,
        int presignDefaultSeconds,
        int presignMaxSeconds,
        long maxTextPreviewBytes,
        int thumbnailSize,
        List<String> allowedExtensions,
        List<String> allowedImageExtensions
) {
}
