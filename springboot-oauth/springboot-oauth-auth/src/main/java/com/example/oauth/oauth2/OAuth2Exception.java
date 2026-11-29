package com.example.oauth.oauth2;

import lombok.Getter;

/**
 * OAuth2 协议异常（RFC 6749 标准错误）
 * <p>
 * 由 {@link OAuth2ExceptionHandler} 转换为 {error, error_description} 标准错误响应，
 * 仅在 oauth2 包内的端点生效，不影响现有全局异常处理。
 */
@Getter
public class OAuth2Exception extends RuntimeException {

    /** RFC 6749 错误码（如 invalid_request / invalid_client / invalid_grant / unauthorized_client / unsupported_grant_type / access_denied） */
    private final String error;

    /** 错误描述 */
    private final String errorDescription;

    /** HTTP 状态码 */
    private final int httpStatus;

    public OAuth2Exception(String error, String errorDescription) {
        this(error, errorDescription, 400);
    }

    public OAuth2Exception(String error, String errorDescription, int httpStatus) {
        super(errorDescription);
        this.error = error;
        this.errorDescription = errorDescription;
        this.httpStatus = httpStatus;
    }

    @Override
    public Throwable fillInStackTrace() {
        return this;
    }
}