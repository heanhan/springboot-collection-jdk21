package com.example.sharding.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 旅游产品出参（广播表）
 */
@Data
public class TravelVo {

    /**
     * 产品 ID：应用侧雪花算法生成，非数据库自增
     */
    private Long id;

    /**
     * 产品名称
     */
    private String travelName;

    /**
     * 目的地
     */
    private String destination;

    /**
     * 行程天数
     */
    private Integer days;

    /**
     * 单价
     */
    private BigDecimal price;

    /**
     * 状态：ON_SALE / OFF_SALE
     */
    private String status;

    /**
     * 创建时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdTime;

    /**
     * 最后修改时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastModifiedTime;
}
