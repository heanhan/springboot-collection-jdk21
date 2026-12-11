package com.example.sharding.model.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 订单分页出参
 *
 * <p>不直接返回 Spring Data 的 {@code Page}：一是 Page 接口在 3.x 中序列化会有额外告警，
 * 二是这里需要携带 {@code routeHint}——说明本次分页在分片层面发生了什么事。
 */
@Data
public class OrderPageVo {

    /**
     * 页码（从 1 开始）
     */
    private Integer pageNum;

    /**
     * 每页条数
     */
    private Integer pageSize;

    /**
     * 满足条件的总记录数（由 ShardingSphere 对各分片 COUNT 结果求和得到）
     */
    private Long total;

    /**
     * 总页数
     */
    private Integer totalPages;

    /**
     * 当前页数据
     */
    private List<TravelOrderVo> content = new ArrayList<TravelOrderVo>();

    /**
     * 路由提示：命中了几个分片、每片取多少行、为什么深翻页会变慢
     */
    private String routeHint;
}
