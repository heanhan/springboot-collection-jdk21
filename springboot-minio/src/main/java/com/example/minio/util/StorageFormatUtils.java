package com.example.minio.util;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 文件大小与时间格式化工具。
 *
 * <p>MinIO SDK 返回的是字节数与 UTC 时间，接口直接给前端不够直观。教程中统一把大小转成
 * {@code 1.50 MB}，把时间转成仓库约定的 {@code yyyy-MM-dd HH:mm:ss} 本地时间。</p>
 */
public final class StorageFormatUtils {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private StorageFormatUtils() {
    }

    /**
     * 字节数转可读大小。
     */
    public static String humanSize(Long bytes) {
        if (bytes == null || bytes <= 0) {
            return "0 B";
        }
        double value = bytes;
        String[] units = {"B", "KB", "MB", "GB", "TB"};
        int unitIndex = 0;
        while (value >= 1024 && unitIndex < units.length - 1) {
            value /= 1024;
            unitIndex++;
        }
        if (unitIndex == 0) {
            return (long) value + " B";
        }
        return String.format("%.2f %s", value, units[unitIndex]);
    }

    /**
     * MinIO 返回的 ZonedDateTime 转本地字符串。
     */
    public static String localDateTime(ZonedDateTime value) {
        if (value == null) {
            return "";
        }
        return value.withZoneSameInstant(ZoneId.systemDefault()).format(DATE_TIME);
    }

    /**
     * 当前时间的展示字符串。
     */
    public static String now() {
        return ZonedDateTime.now(ZoneId.systemDefault()).format(DATE_TIME);
    }
}
