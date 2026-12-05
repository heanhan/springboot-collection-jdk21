package com.example.minio.vo;

/**
 * 文本预览返回。
 *
 * <p>对象存储不适合把任意大文本一次性返回给浏览器。教程里先按配置截取最大预览字节数，
 * 再解码成字符串，这样既能演示在线查看，又不会把几百 MB 文本塞进内存。</p>
 *
 * @param bucket 桶名
 * @param objectName 对象名
 * @param fileName 文件名
 * @param content 文本内容（可能被截断）
 * @param totalBytes 对象总字节数
 * @param returnedBytes 本次返回的字节数
 * @param truncated 是否截断
 * @param encoding 解码字符集
 */
public record TextPreviewVo(
        String bucket,
        String objectName,
        String fileName,
        String content,
        Long totalBytes,
        Long returnedBytes,
        Boolean truncated,
        String encoding
) {
}
