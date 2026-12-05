package com.example.minio.util;

import com.example.common.exceptins.BizException;
import com.example.minio.common.MinioErrorEnum;
import io.minio.errors.ErrorResponseException;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.SocketTimeoutException;

/**
 * MinIO SDK 调用包装工具。
 *
 * <p>MinIO Java SDK 很多方法声明了受检异常，如果每个 Service 都写 {@code try/catch/throws Exception}，
 * Controller 会变成大量样板代码。这里统一做三件事：</p>
 * <ol>
 *     <li>捕获 SDK 异常并转换为项目约定的 {@code BizException}。</li>
 *     <li>把 {@code NoSuchKey}、{@code NoSuchBucket} 等常见 S3 错误转成更直观的业务提示。</li>
 *     <li>保留原始异常 message，便于学习者定位 MinIO 返回体。</li>
 * </ol>
 */
@Slf4j
public final class MinioExecution {

    private MinioExecution() {
    }

    /**
     * 可抛出异常的 MinIO 操作，便于在 lambda 中直接调用 SDK。
     */
    @FunctionalInterface
    public interface MinioAction<T> {
        T run() throws Exception;
    }

    /**
     * 执行返回对象的 MinIO 操作。
     *
     * @param action 业务动作名称，用于日志和错误提示
     * @param operation SDK 调用
     * @return SDK 返回结果
     */
    public static <T> T exec(String action, MinioAction<T> operation) {
        try {
            return operation.run();
        } catch (Exception exception) {
            throw map(action, exception);
        }
    }

    /**
     * 执行无返回值的 MinIO 操作。
     */
    public static void execVoid(String action, MinioVoidAction operation) {
        try {
            operation.run();
        } catch (Exception exception) {
            throw map(action, exception);
        }
    }

    /**
     * 无返回值版本的动作接口。
     */
    @FunctionalInterface
    public interface MinioVoidAction {
        void run() throws Exception;
    }

    /**
     * 将 MinIO / IO 异常映射为业务异常。
     */
    public static BizException map(String action, Exception exception) {
        String detail = detail(action, exception);
        log.error("MinIO 操作失败: action={}", action, exception);

        if (exception instanceof ErrorResponseException errorResponseException) {
            String code = errorResponseException.errorResponse().code();
            if ("NoSuchBucket".equals(code)) {
                return new BizException(MinioErrorEnum.BUCKET_NOT_FOUND.getResultCode(), detail);
            }
            if ("NoSuchKey".equals(code) || "NotFound".equals(code)) {
                return new BizException(MinioErrorEnum.OBJECT_NOT_FOUND.getResultCode(), detail);
            }
            if ("BucketAlreadyOwnedByYou".equals(code) || "BucketAlreadyExists".equals(code)) {
                return new BizException(MinioErrorEnum.BUCKET_NAME_INVALID.getResultCode(), detail);
            }
            if ("ObjectAlreadyExists".equals(code)) {
                return new BizException(MinioErrorEnum.OBJECT_EXISTS.getResultCode(), detail);
            }
            if ("SignatureDoesNotMatch".equals(code) || "InvalidAccessKeyId".equals(code)) {
                return new BizException(MinioErrorEnum.STORAGE_ERROR.getResultCode(),
                        detail + "。请检查 minio.accessKey / minio.secretKey 是否正确");
            }
        }

        if (exception instanceof IOException || exception instanceof SocketTimeoutException) {
            return new BizException(MinioErrorEnum.STORAGE_ERROR.getResultCode(),
                    detail + "。请检查 MinIO 服务是否已启动、地址是否可访问");
        }

        return new BizException(MinioErrorEnum.STORAGE_ERROR.getResultCode(), detail);
    }

    /**
     * 构造统一的错误说明文本。
     */
    private static String detail(String action, Exception exception) {
        String message = exception.getMessage();
        if (message == null || message.isBlank()) {
            message = exception.getClass().getSimpleName();
        }
        return "MinIO 操作失败[" + action + "]: " + message;
    }
}
