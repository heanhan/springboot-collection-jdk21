package com.example.minio.common;

import com.example.common.exceptins.BaseErrorInfoInterface;

/**
 * MinIO 学习模块专属错误码。
 *
 * <p>错误码区间 {@code 1100~1199} 留给对象存储模块，避免与公共 {@code CommonEnum} 混淆。
 * Controller / Service 不直接返回魔法值，而是抛 {@code BizException}，由全局异常处理器统一包装。</p>
 */
public enum MinioErrorEnum implements BaseErrorInfoInterface {

    /** MinIO 服务端操作失败。 */
    STORAGE_ERROR(1100, "对象存储操作失败"),

    /** 存储桶不存在。 */
    BUCKET_NOT_FOUND(1101, "存储桶不存在"),

    /** 对象不存在。 */
    OBJECT_NOT_FOUND(1102, "文件对象不存在"),

    /** 上传文件为空。 */
    FILE_EMPTY(1103, "上传文件为空"),

    /** 上传文件超过限制。 */
    FILE_TOO_LARGE(1104, "上传文件超过大小限制"),

    /** 文件类型不在白名单。 */
    FILE_TYPE_NOT_ALLOWED(1105, "文件类型不允许"),

    /** 对象已存在，调用方需明确覆盖策略。 */
    OBJECT_EXISTS(1106, "文件对象已存在"),

    /** 桶名称不合法。 */
    BUCKET_NAME_INVALID(1107, "存储桶名称不合法"),

    /** 对象名称不合法。 */
    OBJECT_NAME_INVALID(1108, "文件对象名称不合法"),

    /** 分片上传会话不存在或已过期。 */
    CHUNK_SESSION_NOT_FOUND(1109, "分片上传会话不存在"),

    /** 分片尚未全部上传。 */
    CHUNK_NOT_COMPLETE(1110, "分片尚未全部上传，不能合并"),

    /** 分片大小不满足 MinIO 合并要求。 */
    CHUNK_SIZE_INVALID(1111, "分片大小不满足 MinIO 合并要求"),

    /** 预签名有效期非法。 */
    PRESIGN_EXPIRE_INVALID(1112, "预签名有效期非法"),

    /** 本地路径非法，可能试图越权访问目录外文件。 */
    LOCAL_PATH_INVALID(1113, "本地路径非法"),

    /** 图片无法解析或不是允许的图片格式。 */
    IMAGE_INVALID(1114, "图片内容无效"),

    /** 缩略图生成失败。 */
    THUMBNAIL_FAILED(1115, "缩略图生成失败"),

    /** 文本预览失败。 */
    TEXT_PREVIEW_FAILED(1116, "文本预览失败"),

    /** 请求缺少文件名。 */
    PARAM_MISSING_FILE_NAME(1117, "缺少文件名"),

    /** 通用请求参数错误。 */
    PARAM_ERROR(1118, "请求参数错误");

    private final Integer resultCode;
    private final String resultMsg;

    MinioErrorEnum(Integer resultCode, String resultMsg) {
        this.resultCode = resultCode;
        this.resultMsg = resultMsg;
    }

    @Override
    public Integer getResultCode() {
        return resultCode;
    }

    @Override
    public String getResultMsg() {
        return resultMsg;
    }
}
