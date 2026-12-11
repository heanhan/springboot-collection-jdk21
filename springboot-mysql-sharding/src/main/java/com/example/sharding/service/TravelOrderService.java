package com.example.sharding.service;

import com.example.sharding.model.dto.OrderPageQueryDto;
import com.example.sharding.model.dto.TravelOrderCreateDto;
import com.example.sharding.model.vo.OrderPageVo;
import com.example.sharding.model.vo.OrderStatisticsVo;
import com.example.sharding.model.vo.RoutePreviewVo;
import com.example.sharding.model.vo.TravelOrderVo;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 订单服务 —— 分库分表核心场景
 *
 * <p>接口方法按「路由代价」从低到高排列，学习时建议按顺序调用并对照日志
 * （括号里写的是命中的物理节点数，同库多表会被合并进一条 UNION ALL，所以 Actual SQL 的日志行数会更少）：
 * <br>① create / getById（库键+表键，1 个节点）
 * <br>② listByUser（库键，2 个节点 → 1 行 UNION ALL）
 * <br>③ listByStatus（无分片键，4 个节点 → 按库 2 行 UNION ALL）
 * <br>④ page / statistics / groupAmountByUser（跨分片归并）
 * <br>⑤ listWithItems / listWithTravel（绑定表、广播表 JOIN）
 * <br>⑥ previewRoute（Java 复算路由，用于建立直觉）
 *
 * <p>Hint 强制路由在 {@link TravelRouteLogService} 中单独演示：标准分片策略（本服务的 MOD）
 * 只从 SQL 条件取值，即使设置了 HintManager 也不会生效，必须使用 hint 策略的表才能真正体验 Hint 路由。
 */
public interface TravelOrderService {

    /**
     * 创建订单 + 明细：演示主键生成与「一次业务写入落到多张物理表」
     */
    TravelOrderVo create(TravelOrderCreateDto dto);

    /**
     * 批量造演示数据（不同 user_id / 不同金额），便于观察聚合与分页效果
     *
     * @return 每个用户新建的订单数量说明
     */
    Map<String, String> seedDemoOrders();

    /**
     * 精准路由查询：id（分表键）+ userId（分库键）
     */
    TravelOrderVo getById(Long id, Long userId);

    /**
     * 单库多表查询：只带分库键
     */
    List<TravelOrderVo> listByUser(Long userId);

    /**
     * 全分片查询：不带任何分片键
     */
    List<TravelOrderVo> listByStatus(String orderStatus);

    /**
     * 范围查询：分片键不在条件里，无法裁剪节点
     */
    List<TravelOrderVo> listByTravelDateRange(LocalDate begin, LocalDate end);

    /**
     * 跨分片分页
     */
    OrderPageVo page(OrderPageQueryDto query);

    /**
     * 带分片键的聚合统计（COUNT + SUM）
     */
    OrderStatisticsVo statisticsByUser(Long userId);

    /**
     * GROUP BY + ORDER BY 跨分片归并：每个分片各自分组，归并引擎再二次分组排序
     */
    List<OrderStatisticsVo> groupAmountByUser();

    /**
     * 绑定表关联查询：订单 JOIN 明细
     */
    List<TravelOrderVo> listWithItems(Long userId);

    /**
     * 分片表 JOIN 广播表：订单 JOIN 线路
     */
    List<TravelOrderVo> listWithTravel(Long userId);

    /**
     * 带分片键的更新
     */
    TravelOrderVo updateStatus(Long id, Long userId, String orderStatus);

    /**
     * 带分片键的删除（同时删除明细）
     */
    int remove(Long id, Long userId);

    /**
     * 路由预览：用 Java 复算分片算法，给出预期落点
     */
    RoutePreviewVo previewRoute(Long userId, Long orderId);
}
