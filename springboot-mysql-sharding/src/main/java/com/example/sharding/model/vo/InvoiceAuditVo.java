package com.example.sharding.model.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 分片审计演示出参
 *
 * <p>一次调用里跑两条「不含分片键」的查询：一条被审计器拦下（记录异常信息），
 * 一条在 SQL 前加 ShardingSphere 内联 Hint 关闭审计后放行（返回全扇出结果）。
 * 学习者是直接看返回值，而不是去猜「审计到底拦不拦 SELECT」。
 */
@Data
public class InvoiceAuditVo {

    /**
     * 演示用的逻辑表名
     */
    private String logicTable;

    /**
     * 生效的审计器名（规则文件 auditors 段的 key）
     */
    private String auditName;

    /**
     * 第一步：不带分片键的 JPQL 查询是否被拦截
     */
    private Boolean blockedWithoutHint = Boolean.FALSE;

    /**
     * 被拦截时捕获到的异常信息（含 ShardingSphere 原始报错文案）
     */
    private String blockedMessage;

    /**
     * 第二步：加上内联 Hint 后查询返回的行数
     */
    private Integer rowsWithAuditDisabled = 0;

    /**
     * 使用的内联 SQL Hint 原文
     */
    private String sqlHint;

    /**
     * 放行后命中的物理节点数（等于物理节点总数）；日志里的 Actual SQL 行数会更少，
     * 因为同库的多张表被合并成一条 UNION ALL
     */
    private Integer expectedSqlCount;

    /**
     * 逐步说明，前端与日志对照用
     */
    private List<String> steps = new ArrayList<String>();

    /**
     * 结论与注意事项
     */
    private String note;
}
