package com.example.minio.util;

import com.example.common.exceptins.BizException;
import com.example.minio.common.MinioErrorEnum;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 对象存储路径与文件名校验工具。
 *
 * <p><b>为什么必须做这些处理？</b></p>
 * <ul>
 *     <li>对象名虽然可以包含 {@code /}，但它是完整 key，不是真实文件系统路径。若直接拼接用户上传的文件名，
 *         可能出现 {@code ../../secret.txt} 这类路径穿越语义，导致列表、下载、回收站逻辑混乱。</li>
 *     <li>浏览器上传的原始文件名可能包含控制字符、路径分隔符或重复后缀，需要清洗。</li>
 *     <li>桶名虽然 MinIO SDK 会校验，但提前校验能返回更符合业务语义的错误。</li>
 * </ul>
 */
public final class MinioObjectUtils {

    private MinioObjectUtils() {
    }

    /**
     * 校验桶名。
     *
     * <p>MinIO 桶名基本规则：3~63 位，小写字母、数字、点号、连字符，不能以分隔符开头或结尾。
     * 这里采用宽松正则，非法情况直接抛业务异常。</p>
     */
    public static String requireBucket(String bucket) {
        if (bucket == null || bucket.isBlank()) {
            throw new BizException(MinioErrorEnum.BUCKET_NAME_INVALID.getResultCode(), "桶名不能为空");
        }
        String value = bucket.trim();
        if (!value.matches("^[a-z0-9][a-z0-9.\\-]{1,61}[a-z0-9]$")) {
            throw new BizException(MinioErrorEnum.BUCKET_NAME_INVALID.getResultCode(),
                    "桶名只能使用小写字母、数字、点号和连字符，长度需在 3~63 之间: " + value);
        }
        return value;
    }

    /**
     * 校验对象名，不允许空对象名，也不允许路径穿越段 {@code ..}。
     */
    public static String requireObject(String objectName) {
        String value = normalize(objectName);
        if (value.isBlank()) {
            throw new BizException(MinioErrorEnum.OBJECT_NAME_INVALID.getResultCode(), "对象名不能为空");
        }
        if (containsTraversal(value)) {
            throw new BizException(MinioErrorEnum.OBJECT_NAME_INVALID.getResultCode(),
                    "对象名不允许包含 .. 路径穿越: " + value);
        }
        return value;
    }

    /**
     * 规范化对象路径：统一反斜杠、去掉重复斜杠、去掉首尾斜杠。
     */
    public static String normalize(String rawPath) {
        if (rawPath == null) {
            return "";
        }
        String value = rawPath.replace('\\', '/').trim();
        value = value.replaceAll("/+", "/");
        value = value.replaceAll("^/+", "");
        value = value.replaceAll("/+$", "");
        return value;
    }

    /**
     * 清洗原始文件名，只保留最后一段，避免客户端传 {@code /etc/passwd} 这类文件名。
     */
    public static String safeFileName(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return "file-" + UUID.randomUUID();
        }
        String value = originalFilename.replace('\\', '/');
        int slash = value.lastIndexOf('/');
        if (slash >= 0) {
            value = value.substring(slash + 1);
        }
        value = value.chars()
                .filter(ch -> !Character.isISOControl(ch))
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString();
        value = value.replaceAll("[<>:\"/\\\\|?*]+", "_");
        value = value.trim();
        if (value.isBlank()) {
            return "file-" + UUID.randomUUID();
        }
        return value;
    }

    /**
     * 生成唯一对象名。
     *
     * <p>真实系统常见做法是“日期目录 + UUID + 原始后缀”。这样即使两个用户上传同名文件，也不会互相覆盖，
     * 同时保留原始后缀便于预览和下载。</p>
     */
    public static String uniqueObjectName(String prefix, String originalFilename) {
        String normalizedPrefix = normalize(prefix);
        String fileName = safeFileName(originalFilename);
        String extension = extension(fileName);
        String uniqueName = UUID.randomUUID().toString().replace("-", "");
        if (!extension.isBlank()) {
            uniqueName = uniqueName + "." + extension;
        }
        return joinPath(normalizedPrefix, uniqueName);
    }

    /**
     * 保留用户输入的对象名，但清洗非法字符。
     */
    public static String keepObjectName(String prefix, String originalFilename) {
        String normalizedPrefix = normalize(prefix);
        String fileName = safeFileName(originalFilename);
        return joinPath(normalizedPrefix, fileName);
    }

    /**
     * 拼接路径，自动处理空前缀和重复斜杠。
     */
    public static String joinPath(String first, String second) {
        String left = normalize(first);
        String right = normalize(second);
        if (left.isBlank()) {
            return right;
        }
        if (right.isBlank()) {
            return left;
        }
        return left + "/" + right;
    }

    /**
     * 获取小写后缀，不包含点号。
     */
    public static String extension(String fileName) {
        if (fileName == null) {
            return "";
        }
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /**
     * 校验文件后缀是否在白名单内。传空集合表示不限制。
     */
    public static void requireAllowedExtension(List<String> allowedExtensions, String fileName) {
        if (allowedExtensions == null || allowedExtensions.isEmpty()) {
            return;
        }
        Set<String> allowed = new LinkedHashSet<>(allowedExtensions);
        String extension = extension(fileName);
        if (extension.isBlank() || !allowed.contains(extension)) {
            throw new BizException(MinioErrorEnum.FILE_TYPE_NOT_ALLOWED.getResultCode(),
                    "仅允许上传以下类型: " + String.join(",", allowed));
        }
    }

    /**
     * 判断对象路径是否包含 {@code ..} 段。
     */
    public static boolean containsTraversal(String path) {
        return Arrays.stream(normalize(path).split("/")).anyMatch(".."::equals);
    }

    /**
     * 对对象路径逐段编码，保留 {@code /} 作为路径分隔符。
     */
    public static String encodePath(String path) {
        String normalized = normalize(path);
        if (normalized.isBlank()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        String[] parts = normalized.split("/");
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                builder.append('/');
            }
            builder.append(URLEncoder.encode(parts[i], StandardCharsets.UTF_8).replace("+", "%20"));
        }
        return builder.toString();
    }

    /**
     * 生成下载/预览响应头里的文件名，同时提供 ASCII 兼容名和 UTF-8 扩展名。
     */
    public static String contentDisposition(String type, String fileName) {
        String safe = safeFileName(fileName);
        String ascii = safe.replaceAll("[^\\x20-\\x7E]", "_").replace("\"", "'");
        String encoded = URLEncoder.encode(safe, StandardCharsets.UTF_8).replace("+", "%20");
        return type + "; filename=\"" + ascii + "\"; filename*=UTF-8''" + encoded;
    }
}
