package com.example.sharding.dao;

import com.example.sharding.entity.TravelRouteLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 链路日志 DAO —— 配合 Hint 分片（规则中该表的 databaseStrategy / tableStrategy 均为 hint）
 *
 * <p>这里的每个方法名都不含分片键，路由结果完全取决于调用时 {@code HintManager} 是否设置了值
 * （「节点数」是真实执行的分片数，「日志行数」是 sql-show 打印的 Actual SQL 条数，同库多表会被合并成一条 UNION ALL）：
 * <br>· 未设置 → 4 个节点，日志 2 行（每库一条 UNION ALL）；
 * <br>· 设置库 + 表 → 1 个节点，日志 1 行；
 * <br>· 只设置库（{@code setDatabaseShardingValue}）→ 该库的 2 张表 = 2 个节点，日志 1 行。
 */
@Repository
public interface TravelRouteLogDao extends JpaRepository<TravelRouteLog, Long> {

    /**
     * 按调用链 ID 查询（非分片键，用于观察 Hint 带来的 SQL 条数差异）
     */
    List<TravelRouteLog> findByTraceId(String traceId);
}
