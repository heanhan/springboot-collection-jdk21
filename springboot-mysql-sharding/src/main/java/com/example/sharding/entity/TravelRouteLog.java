package com.example.sharding.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * 链路日志（Hint 分表示例，仅在 profile = sharding 下可用）
 *
 * <p>这张表刻意<b>没有</b>任何可作为分片键的业务列：SQL 的 where 条件里永远是 trace_id / log_content，
 * 分片依据来自代码里 {@code HintManager} 塞入的线程级提示值。对应规则见
 * {@code sharding-rule.yaml} 中 {@code t_travel_route_log} 的 {@code databaseStrategy: hint} /
 * {@code tableStrategy: hint}。
 *
 * <p>典型用途：分片键不在 SQL 里（如按租户上下文路由、按上游透传的分片标记路由）。
 * 代价是「路由意图从 SQL 转移到了 Java」，必须由 {@code try-with-resources} 保证 Hint 作用域，
 * 否则线程池复用线程时会把分片值泄漏给下一个请求。
 */
@Getter
@Setter
@ToString(callSuper = true)
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "t_travel_route_log")
public class TravelRouteLog extends BaseEntity {

    /**
     * 调用链ID，普通查询条件
     */
    private String traceId;

    /**
     * 日志内容
     */
    private String logContent;

    /**
     * 写入时 Hint 指定的分表下标，冗余存一列便于肉眼验证「Hint 是否生效」
     */
    private String hintTargetIndex;
}
