package com.example.sharding.model.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 旅游产品入参（广播表 t_travel 的新增 / 修改入参）
 *
 * <p>广播表没有分片键，入参与普通单表完全一致——这正是广播表的教学价值：
 * 「小表、读多写少、需要和分片表 JOIN」的字典类数据，用广播表就不必考虑路由问题。
 */
@Data
public class TravelDto {

    /**
     * 产品 ID：新增时留空（由应用侧雪花算法生成），修改时必填
     */
    private Long id;

    /**
     * 产品名称
     */
    @NotBlank(message = "产品名称不能为空")
    private String travelName;

    /**
     * 目的地
     */
    @NotBlank(message = "目的地不能为空")
    private String destination;

    /**
     * 行程天数
     */
    @Min(value = 1, message = "行程天数至少为 1 天")
    private Integer days;

    /**
     * 单价（元）
     */
    @DecimalMin(value = "0.01", message = "单价必须大于 0")
    private BigDecimal price;

    /**
     * 状态，取值见 TravelStatus：ON_SALE / OFF_SALE
     */
    private String status;
}
