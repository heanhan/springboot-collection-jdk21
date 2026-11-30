package com.example.spring.ai.exception;

import com.example.spring.ai.model.vo.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理：参数错误返回 400，模型服务错误返回 502，未知错误返回 500。
 */
@RestControllerAdvice
public class GlobalExceptionHandler
{
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException exception,
            HttpServletRequest request)
    {
        String message = "请求参数不合法";
        if (!exception.getBindingResult().getFieldErrors().isEmpty())
        {
            message = exception.getBindingResult().getFieldErrors().get(0).getDefaultMessage();
        }
        return buildError(HttpStatus.BAD_REQUEST, message, request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException exception,
            HttpServletRequest request)
    {
        return buildError(HttpStatus.BAD_REQUEST, "请求体不是合法的 JSON", request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> handleMethodNotSupported(HttpRequestMethodNotSupportedException exception,
            HttpServletRequest request)
    {
        return buildError(HttpStatus.METHOD_NOT_ALLOWED, "请求方法不支持", request);
    }

    @ExceptionHandler(AIServiceException.class)
    public ResponseEntity<ApiError> handleAIService(AIServiceException exception, HttpServletRequest request)
    {
        return buildError(exception.getStatus(), exception.getMessage(), request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnknown(Exception exception, HttpServletRequest request)
    {
        // 只记录异常类型，避免 SDK 报文或请求内容进入日志。
        log.error("未处理异常，类型={}", exception.getClass().getName());
        return buildError(HttpStatus.INTERNAL_SERVER_ERROR, "服务内部错误", request);
    }

    private ResponseEntity<ApiError> buildError(HttpStatus status, String message,
            HttpServletRequest request)
    {
        ApiError error = new ApiError();
        error.setStatus(status.value());
        error.setError(status.getReasonPhrase());
        error.setMessage(message);
        error.setPath(request.getRequestURI());
        error.setTimestamp(System.currentTimeMillis());
        return ResponseEntity.status(status).body(error);
    }
}
