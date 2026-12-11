package com.example.sharding.model.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 订单分页查询入参 —— 演示「跨分片分页」
 *
 * <p>传 userId 与不传 userId，分页代价完全不同：
 * <br>· 传 userId：只路由 1 库 2 表，每片取 offset+size 行；
 * <br>· 不传：路由 4 张表，每片取 offset+size 行，内存归并后再截断，深翻页代价成倍增加。
 * 接口返回体里会把两种情况的命中节点数与日志行数一并给出；分页（LIMIT/ORDER BY）会让
 * ShardingSphere 放弃同库 UNION ALL 合并，所以这里「节点数 == 日志行数」，便于逐条对照。
 */
@Data
public class OrderPageQueryDto {

    /**
     * 分库键；为空则触发全分片路由
     */
    private Long userId;

    /**
     * 订单状态；当 userId 为空时作为唯一的过滤条件
     */
    private String orderStatus;

    /**
     * 页码，从 1 开始
     */
    @Min(value = 1, message = "页码最小为 1")
    private Integer pageNum = 1;

    /**
     * 每页条数，限制上限避免一次拉取过多分片数据
     */
    @Min(value = 1, message = "每页条数最小为 1")
    @Max(value = 100, message = "每页条数最大为 100")
    private Integer pageSize = 10;
}
