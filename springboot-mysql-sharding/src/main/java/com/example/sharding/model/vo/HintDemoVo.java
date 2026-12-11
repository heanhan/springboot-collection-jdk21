package com.example.sharding.model.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * Hint 强制路由演示出参
 *
 * <p>同一个「不含分片键」的查询执行两次：一次正常执行（全分片路由），一次在
 * {@code HintManager} 中预先塞入分片值（精准路由）。返回体把两次结果条数与预期命中的物理节点数并列，
 * 学习者可以直接看到 Hint 的作用，而不必只靠读日志理解。
 *
 * <p>注意 {@code sqlCount*} 字段是<b>命中的物理节点数</b>，不是日志行数：同一库的多张表会被
 * 改写成一条 {@code UNION ALL}，所以 Actual SQL 的日志行数可能小于节点数。
 */
@Data
public class HintDemoVo {

    /**
     * 演示用的逻辑 SQL 描述（JPA 方法名，非真实 SQL 文本）
     */
    private String logicQuery;

    /**
     * 未使用 Hint 时返回的行数
     */
    private Integer rowsWithoutHint = 0;

    /**
     * 未使用 Hint 时命中的物理节点数（等于物理节点总数；日志行数按库合并后会更少）
     */
    private Integer sqlCountWithoutHint;

    /**
     * 使用 Hint 后返回的行数
     */
    private Integer rowsWithHint = 0;

    /**
     * 使用 Hint 后命中的物理节点数
     */
    private Integer sqlCountWithHint;

    /**
     * Hint 指定的目标节点，例如 ds_1.t_travel_order_1
     */
    private String hintTargetNode;

    /**
     * Hint 设置过程说明
     */
    private List<String> hintSteps = new ArrayList<String>();

    /**
     * 结论与注意事项
     */
    private String note;
}
