package com.example.sharding.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;

/**
 * 旅游发票（分片审计示例表）
 *
 * <p>分片方式与 {@link TravelOrder} 完全相同（user_id 分库 + id 分表），存在的唯一意义是承载
 * {@code auditStrategy}。分片审计会拦截「SQL 里没有分片键条件」的语句，而 5.5.3 的判定范围是
 * 所有 {@code DMLStatement}（SELECT 也在其中），挂在订单主表上会让「全路由」演示接口全部报错，
 * 因此单独用一张表演示，规则见 sharding-rule.yaml 的 {@code t_travel_invoice} 段。
 *
 * <p>业务上这张表也说得通：发票按月批量开票时最容易写出「无条件全表 UPDATE」，
 * 生产接入分库分表后，这类 SQL 应该在启动阶段就被拦住，而不是等它扫完 4 亿行。
 */
@Getter
@Setter
@ToString(callSuper = true)
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "t_travel_invoice")
public class TravelInvoice extends BaseEntity {

    /**
     * 申请用户ID，分库键。审计要求每条 SQL 都带上它
     */
    private Long userId;

    /**
     * 关联订单ID
     */
    private Long orderId;

    /**
     * 发票抬头
     */
    private String invoiceTitle;

    /**
     * 纳税人识别号
     */
    private String taxNo;

    /**
     * 开票金额
     */
    @Column(precision = 10, scale = 2)
    private BigDecimal amount;

    /**
     * 开票状态，取值见 {@link com.example.sharding.enums.InvoiceStatus}
     */
    private String invoiceStatus;
}
