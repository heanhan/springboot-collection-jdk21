package com.example.sharding.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.format.annotation.DateTimeFormat;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 数据库实体基类，声明数据库实体类共有属性
 *
 * @MappedSuperclass 表示一个类是某些实体类的超类，它不会直接映射为数据库表，但是可以被其他实体类继承，
 * 它的子类映射的数据库表中会包含它自身声明的属性。
 *
 * <p><b>分库分表场景下主键为什么要写成 IDENTITY？</b>
 * <br>{@code GenerationType.IDENTITY} 的含义是「主键由数据库/驱动侧生成」，Hibernate 生成 INSERT 语句时
 * 会<b>省略主键列</b>并调用 {@code getGeneratedKeys()} 回读。ShardingSphere 正是利用这一点：
 * 发现 INSERT 中缺少 {@code keyGenerateStrategy.column} 声明的列时，先用自己的算法（本案例是 SNOWFLAKE）
 * 生成主键再改写 SQL，最后把生成的主键包装成 {@code GeneratedKeysResultSet} 返回给 Hibernate。
 * 于是「分片表主键由 ShardingSphere 全局生成」与「JPA 自增主键写法」可以共存，业务代码无需改动。
 *
 * <p>反之，如果实体写成 {@code SEQUENCE} 或手工赋值（把 id 显式放进 INSERT 列），
 * ShardingSphere 就不会介入主键生成，多个分片的 AUTO_INCREMENT 会造成主键重复。
 * 这是分库分表改造中最常见的一个坑，见 {@link Travel} 中对广播表主键的处理。
 */
@Getter
@Setter
@MappedSuperclass
public abstract class BaseEntity implements Serializable {
    /**
     * ID，唯一标识列。分片表下由 ShardingSphere 的 SNOWFLAKE 键生成器赋值，不使用 MySQL AUTO_INCREMENT
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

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
     * 创建人ID
     */
    private Long creatorId;

    /**
     * 最后修改人ID
     */
    private Long lastModifierId;

    /**
     * false:0 无效
     * true:1 有效 默认
     */
    private Boolean isDeleted;
}
