package com.example.oauth.security.starter;

import com.example.common.result.ResultBody;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** 方法级权限拒绝统一返回 403。 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class OAuthSecurityExceptionHandler {

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ResultBody<Void>> handleAccessDenied(AccessDeniedException exception) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ResultBody.error(HttpStatus.FORBIDDEN.value(), "无访问权限"));
    }
}
