package com.example.minio.dto;

import java.util.Map;

/**
 * 文本内容上传请求。
 *
 * <p>业务场景：系统生成配置文本、日志片段、协议说明、临时 JSON，不想先落本地磁盘再上传，
 * 可以直接把字符串交给后端转成对象存储文件。</p>
 *
 * @param bucket 目标桶，空则使用默认桶
 * @param fileName 对象文件名，如 {@code notes/readme.txt}
 * @param content 文本内容
 * @param contentType 为空时根据后缀推断
 * @param overwrite 是否覆盖同名对象
 * @param metadata 用户自定义元数据，例如业务单号、上传人
 * @param tags 对象标签，例如 {@code biz=order}
 */
public record TextUploadRequest(
        String bucket,
        String fileName,
        String content,
        String contentType,
        Boolean overwrite,
        Map<String, String> metadata,
        Map<String, String> tags
) {
}
