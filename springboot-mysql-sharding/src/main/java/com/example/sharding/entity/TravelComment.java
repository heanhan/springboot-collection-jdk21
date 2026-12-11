package com.example.sharding.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * 旅游评价（<b>自定义分片算法</b>示例表，仅在 profile = custom 下可用）
 *
 * <p>分片规则见 {@code custom-sharding-rule.yaml}：
 * <pre>
 *   分库：user_id —— 自定义算法 USER_ID_ABS_MOD_DB（绝对值取余）
 *   分表：comment_date —— 自定义算法 COMMENT_MONTH_TABLE（按 yyyyMM 落到 t_travel_comment_202510 等表）
 * </pre>
 *
 * <p>把日期作为分片键会带来两个必须处理的问题，{@code CommentMonthTableShardingAlgorithm} 中都有对应实现：
 * <br>1）等值查询：日期格式化成 yyyyMM 后与候选真实表名比对；
 * <br>2）范围查询：{@code BETWEEN} 无法算出单一目标，需要遍历区间内的每个月并返回命中的表集合，
 * 月份跨度很大时应结合业务限制查询区间，否则退化为全表路由。
 */
@Getter
@Setter
@ToString(callSuper = true)
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "t_travel_comment")
public class TravelComment extends BaseEntity {

    /**
     * 评价用户ID，分库键
     */
    private Long userId;

    /**
     * 被评价的线路ID
     */
    private Long travelId;

    /**
     * 关联订单ID
     */
    private Long orderId;

    /**
     * 评价内容
     */
    private String content;

    /**
     * 评分 1-5
     */
    private Integer score;

    /**
     * 评价日期，分表键
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate commentDate;
}
