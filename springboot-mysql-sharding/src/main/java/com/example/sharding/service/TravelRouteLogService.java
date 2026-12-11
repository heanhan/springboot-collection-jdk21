package com.example.sharding.service;

import com.example.sharding.model.vo.HintDemoVo;
import com.example.sharding.model.vo.TravelRouteLogVo;

import java.util.List;

/**
 * 链路日志服务 —— Hint 强制路由专项演示
 *
 * <p>为什么单独用一张表演示 Hint？{@code TravelOrder} 用的是标准分片策略（MOD + user_id/id），
 * 从 {@code ShardingStandardRouteEngine} 的实现可以看到：标准策略的分片值只从 SQL 条件解析，
 * HintManager 的值会被忽略。只有把库、表两层策略都配成 {@code hint}（本模块 t_travel_route_log 即如此），
 * Hint 才真正决定路由结果。这一点是 ShardingSphere 使用中最容易被误解的地方之一。
 */
public interface TravelRouteLogService {

    /**
     * 同时指定分库与分表：写入 1 条、读回 1 条，各产生 1 条 Actual SQL
     *
     * @param traceId      调用链 ID
     * @param logContent   日志内容
     * @param databaseName 目标数据源名，内置 HINT_INLINE 算法直接把 Hint 值当数据源名使用，例如 ds_0
     * @param tableIndex   目标分表下标，自定义 TABLE_INDEX_FROM_HINT 算法拼成 t_travel_route_log_{index}
     */
    HintDemoVo routeByDatabaseAndTable(String traceId, String logContent, String databaseName, String tableIndex);

    /**
     * 仅指定分库（{@code setDatabaseShardingValue}）：命中该库下的全部分表
     */
    HintDemoVo routeByDatabaseOnly(String traceId, String logContent, String databaseName);

    /**
     * 对照组：同样条件下不设置 Hint，SQL 广播到 4 个节点
     */
    List<TravelRouteLogVo> listWithoutHint(String traceId);
}
