package com.example.spring.ai.exception;

import org.springframework.http.HttpStatus;

/**
 * AI 服务边界异常。消息必须由应用生成，不能直接拼接 SDK 原始报文。
 */
public class AIServiceException extends RuntimeException
{
    private static final long serialVersionUID = 1L;

    private final HttpStatus status;

    public AIServiceException(String message)
    {
        this(HttpStatus.BAD_GATEWAY, message);
    }

    public AIServiceException(HttpStatus status, String message)
    {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus()
    {
        return status;
    }
}
