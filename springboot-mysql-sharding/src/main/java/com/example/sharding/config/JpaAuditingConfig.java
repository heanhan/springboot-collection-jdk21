package com.example.sharding.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * JPA 审计配置
 *
 * <p>实体的 {@code createdTime} / {@code lastModifiedTime} 使用 {@code @CreatedDate} / {@code @LastModifiedDate}，
 * 必须开启 {@code @EnableJpaAuditing} 才会由 AuditingEntityListener 自动填充，否则保存后为 null。
 *
 * <p>与分库分表的关系：审计字段由应用侧（Hibernate）填充，不依赖数据库的
 * {@code DEFAULT CURRENT_TIMESTAMP}。这一点在分片环境下是优点——
 * 各分片数据库的时区/版本可能不同，由应用统一写入时间可以避免同一条记录在不同分片出现时间口径差异。
 */
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {
}
