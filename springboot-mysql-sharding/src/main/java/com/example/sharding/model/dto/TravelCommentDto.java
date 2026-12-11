package com.example.sharding.model.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * 评价入参 —— 自定义分片算法场景使用
 *
 * <p>两个关键字段分别对应两层路由：
 * <br>· userId → 自定义 USER_ID_ABS_MOD_DB 决定落 sharding_custom_0 / sharding_custom_1；
 * <br>· commentDate → 自定义 COMMENT_MONTH_TABLE 决定落 t_travel_comment_202510 / _202511 / _202512。
 */
@Data
public class TravelCommentDto {

    /**
     * 用户 ID：分库键，允许负数（用于验证绝对值取余逻辑）
     */
    @NotNull(message = "用户 ID 不能为空（分库键）")
    private Long userId;

    /**
     * 关联的旅游产品 ID
     */
    private Long travelId;

    /**
     * 关联的订单 ID
     */
    private Long orderId;

    /**
     * 评价内容
     */
    @NotBlank(message = "评价内容不能为空")
    private String content;

    /**
     * 评分 1~5
     */
    @Min(value = 1, message = "评分最小为 1")
    @Max(value = 5, message = "评分最大为 5")
    private Integer score;

    /**
     * 评价日期：分表键，必须落在建表脚本已创建的月份内（2025-10 ~ 2025-12），
     * 否则自定义算法会抛出「月表不存在」的明确异常
     */
    @NotNull(message = "评价日期不能为空（分表键）")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate commentDate;
}
