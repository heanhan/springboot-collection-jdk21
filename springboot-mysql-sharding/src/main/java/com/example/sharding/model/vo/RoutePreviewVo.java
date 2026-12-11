package com.example.sharding.model.vo;

import lombok.Data;

/**
 * 路由预览结果 —— 用 Java 复算一遍分片算法，帮助学习者建立「分片键值 → 物理节点」的直觉
 *
 * <p>本对象只是<b>预期值</b>，权威结论始终看日志里的 Actual SQL：
 * <br>· Logic SQL 是应用/JPA 发出的原始语句（表名是逻辑表）；
 * <br>· Actual SQL 是改写后真正下发到每个数据源的语句（表名是物理表，参数可能被替换为密文或雪花 ID）。
 * <br>· 一条 Actual SQL 里可能出现多个物理表——同库多表的 SELECT 会被拼成一条 {@code UNION ALL}，
 * 因此「日志行数」小于「命中节点数」，数节点要按语句里的表名来数。
 */
@Data
public class RoutePreviewVo {

    /**
     * 逻辑表名，例如 t_travel_order
     */
    private String logicTable;

    /**
     * 分库键列名
     */
    private String databaseShardingColumn;

    /**
     * 分库键取值
     */
    private String databaseShardingValue;

    /**
     * 分表键列名
     */
    private String tableShardingColumn;

    /**
     * 分表键取值
     */
    private String tableShardingValue;

    /**
     * 预期数据源名，例如 ds_1
     */
    private String predictedDataSource;

    /**
     * 预期物理表名，例如 t_travel_order_1
     */
    private String predictedTable;

    /**
     * 预期完整节点，例如 ds_1.t_travel_order_1
     */
    private String predictedNode;

    /**
     * 精准路由命中的物理节点数（此处恒为 1；日志行数与之一致时说明没发生 UNION ALL 合并）
     */
    private Integer expectedSqlCount;

    /**
     * 若查询不带该分片键，会路由到多少张物理表
     */
    private Integer broadcastNodeCount;

    /**
     * 结论说明
     */
    private String note;
}
