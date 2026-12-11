package com.example.sharding.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 链路日志出参（Hint 分片演示）
 */
@Data
public class TravelRouteLogVo {

    /**
     * 日志 ID：SNOWFLAKE 生成
     */
    private Long id;

    /**
     * 调用链 ID
     */
    private String traceId;

    /**
     * 日志内容
     */
    private String logContent;

    /**
     * 写入时 Hint 指定的分表下标
     */
    private String hintTargetIndex;

    /**
     * 创建时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdTime;
}
