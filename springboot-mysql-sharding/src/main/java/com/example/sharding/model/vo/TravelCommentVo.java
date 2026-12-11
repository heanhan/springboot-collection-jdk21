package com.example.sharding.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 评价出参（自定义分片算法场景）
 */
@Data
public class TravelCommentVo {

    /**
     * 评价 ID：SNOWFLAKE 生成
     */
    private Long id;

    /**
     * 用户 ID（分库键）
     */
    private Long userId;

    /**
     * 产品 ID
     */
    private Long travelId;

    /**
     * 订单 ID
     */
    private Long orderId;

    /**
     * 评价内容
     */
    private String content;

    /**
     * 评分
     */
    private Integer score;

    /**
     * 评价日期（分表键）
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    private LocalDate commentDate;

    /**
     * 创建时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdTime;
}
