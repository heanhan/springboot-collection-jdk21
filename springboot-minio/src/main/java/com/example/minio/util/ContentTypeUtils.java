package com.example.minio.util;

import java.util.Locale;
import java.util.Map;

/**
 * 常见文件后缀与 MIME 类型映射。
 *
 * <p>MinIO 上传时如果不显式设置 Content-Type，SDK 会尝试推断，但为了学习预览效果，
 * 教程中明确设置常见类型的 Content-Type。浏览器的 {@code inline} 预览非常依赖正确的
 * {@code Content-Type}，例如 {@code text/plain}、{@code application/pdf}、{@code image/png}。</p>
 */
public final class ContentTypeUtils {

    private static final Map<String, String> TYPES = Map.ofEntries(
            Map.entry("txt", "text/plain"),
            Map.entry("md", "text/markdown"),
            Map.entry("csv", "text/csv"),
            Map.entry("json", "application/json"),
            Map.entry("xml", "application/xml"),
            Map.entry("html", "text/html"),
            Map.entry("pdf", "application/pdf"),
            Map.entry("doc", "application/msword"),
            Map.entry("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
            Map.entry("xls", "application/vnd.ms-excel"),
            Map.entry("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
            Map.entry("ppt", "application/vnd.ms-powerpoint"),
            Map.entry("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation"),
            Map.entry("zip", "application/zip"),
            Map.entry("jpg", "image/jpeg"),
            Map.entry("jpeg", "image/jpeg"),
            Map.entry("png", "image/png"),
            Map.entry("gif", "image/gif"),
            Map.entry("webp", "image/webp"),
            Map.entry("svg", "image/svg+xml"),
            Map.entry("bmp", "image/bmp"),
            Map.entry("mp3", "audio/mpeg"),
            Map.entry("wav", "audio/wav"),
            Map.entry("mp4", "video/mp4"),
            Map.entry("mov", "video/quicktime")
    );

    private ContentTypeUtils() {
    }

    /**
     * 根据文件名推断 MIME，未知类型返回 {@code application/octet-stream}。
     */
    public static String infer(String fileName, String fallback) {
        String extension = MinioObjectUtils.extension(fileName);
        String type = TYPES.get(extension);
        if (type != null) {
            return type;
        }
        if (fallback != null && !fallback.isBlank()) {
            return fallback;
        }
        return "application/octet-stream";
    }

    /**
     * 是否可尝试在浏览器内直接展示。
     */
    public static boolean inlineFriendly(String contentType) {
        if (contentType == null) {
            return false;
        }
        String lower = contentType.toLowerCase(Locale.ROOT);
        return lower.startsWith("image/")
                || lower.startsWith("text/")
                || lower.equals("application/pdf")
                || lower.equals("application/json")
                || lower.equals("application/xml")
                || lower.startsWith("audio/")
                || lower.startsWith("video/");
    }
}
