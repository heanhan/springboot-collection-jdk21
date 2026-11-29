package com.example.oauth.oauth2;

import com.example.oauth.common.exceptions.BizException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * OAuth2 端点局部异常处理（RFC 6749 标准错误格式）
 * <p>
 * 仅作用于 oauth2 包内的授权端点与令牌端点，返回 {error, error_description}，
 * 不影响现有 GlobalExceptionHandler 对其他接口的处理。
 */
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = {OAuthTokenController.class, OAuthAuthorizeController.class})
public class OAuth2ExceptionHandler {

    /**
     * OAuth2 协议异常 → 标准错误响应
     */
    @ExceptionHandler(OAuth2Exception.class)
    public ResponseEntity<Map<String, Object>> handleOAuth2Exception(OAuth2Exception e) {
        log.warn("OAuth2 错误: {} - {}", e.getError(), e.getErrorDescription());
        return ResponseEntity.status(e.getHttpStatus()).body(buildBody(e.getError(), e.getErrorDescription()));
    }

    /**
     * 缺少必填参数 → invalid_request
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Map<String, Object>> handleMissingParam(MissingServletRequestParameterException e) {
        return ResponseEntity.badRequest().body(buildBody("invalid_request", "缺少必填参数: " + e.getParameterName()));
    }

    /**
     * 兼容现有业务异常（如 OAuthClientService.issueToken 抛出的 BizException）
     */
    @ExceptionHandler(BizException.class)
    public ResponseEntity<Map<String, Object>> handleBizException(BizException e) {
        int status = e.getErrorCode() == null ? 400 : e.getErrorCode();
        String error = status == 401 ? "invalid_client" : "invalid_request";
        log.warn("OAuth2 业务错误: {} - {}", status, e.getErrorMsg());
        return ResponseEntity.status(status).body(buildBody(error, e.getErrorMsg()));
    }

    private Map<String, Object> buildBody(String error, String errorDescription) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", error);
        body.put("error_description", errorDescription);
        return body;
    }
}