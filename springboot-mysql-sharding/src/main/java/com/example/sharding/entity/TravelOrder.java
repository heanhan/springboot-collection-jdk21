package com.example.sharding.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 旅游订单（分片主表）
 *
 * <p>映射的是<b>逻辑表名</b> {@code t_travel_order}，真实表是 {@code ds_0.t_travel_order_0} 等四个节点，
 * 由 {@code sharding-rule.yaml} 决定落到哪一个：
 * <pre>
 *   分库：user_id MOD 2          —— 决定落 ds_0 还是 ds_1
 *   分表：id    MOD 2            —— 决定落 _0 还是 _1
 *   主键：id    SNOWFLAKE 生成   —— 因此 id 既是主键又是分表键，业务侧插入时无需给值
 * </pre>
 *
 * <p>实体刻意不声明 {@code @OneToMany} 关联订单明细：分库分表下懒加载触发的二次 SQL 往往不带分片键，
 * 会造成全分片扫描（甚至被分片审计拦截）。生产中更常见的做法是像 {@code TravelOrderServiceImpl} 那样
 * 分别按分片键查询订单与明细，再在内存中组装，详见 docs 学习文档「关联查询」一节。
 */
@Getter
@Setter
@ToString(callSuper = true)
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "t_travel_order")
public class TravelOrder extends BaseEntity {

    /**
     * 下单用户ID，分库键。任何查询都尽量带上它，否则退化为全路由
     */
    private Long userId;

    /**
     * 旅游线路ID，关联广播表 t_travel.id
     */
    private Long travelId;

    /**
     * 出行日期
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate travelDate;

    /**
     * 订单总金额
     */
    @Column(precision = 10, scale = 2)
    private BigDecimal totalAmount;

    /**
     * 订单状态，取值见 {@link com.example.sharding.enums.OrderStatus}
     */
    private String orderStatus;

    /**
     * 备注
     */
    private String remark;

    /**
     * 压测标记：0 正常流量，1 压测流量。影子库场景据此路由，见 shadow-rule.yaml
     */
    private String stressTag;
}
