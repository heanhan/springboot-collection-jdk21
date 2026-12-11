package com.example.sharding.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import org.springframework.format.annotation.DateTimeFormat;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 旅游线路（广播表）
 *
 * <p>该表在 {@code sharding_ds_0} 与 {@code sharding_ds_1} 中各存在一份结构、内容都相同的表，
 * 由规则文件中的 {@code !BROADCAST} 声明。写操作会被同时下发到所有分片，读操作只需命中任意一个分片。
 *
 * <p><b>为什么不继承 {@link BaseEntity}？</b>
 * <br>{@code BaseEntity} 的主键策略是 {@code IDENTITY}，依赖 ShardingSphere 的 {@code keyGenerateStrategy} 生成主键，
 * 而键生成策略只能配置在 {@code !SHARDING} 规则的分片表上，广播表不属于分片表，无处声明。
 * 若广播表使用 MySQL AUTO_INCREMENT，同一条数据写入两个分片时会各自取号，两个库的 ID 有可能不一致，
 * 因此这里改为「应用侧生成全局唯一 ID 后显式赋值」，本案例复用 springboot-common 的雪花算法工具。
 * 这属于分库分表落地时必须提前规划的一类问题：主键生成方式要与表的分片身份匹配。
 */
@Getter
@Setter
@ToString
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "t_travel")
public class Travel implements Serializable {

    /**
     * 线路ID，由应用侧雪花算法赋值（见 TravelServiceImpl#save）
     */
    @Id
    private Long id;

    /**
     * 线路名称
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
     * 线路挂牌价
     */
    @Column(precision = 10, scale = 2)
    private BigDecimal price;

    /**
     * 上架状态：ON_SALE 在售，OFF_SALE 下架
     */
    private String status;

    /**
     * 创建时间
     */
    @CreatedDate
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdTime;

    /**
     * 最后修改时间
     */
    @LastModifiedDate
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastModifiedTime;

    /**
     * false:0 无效，true:1 有效
     */
    private Boolean isDeleted;
}
