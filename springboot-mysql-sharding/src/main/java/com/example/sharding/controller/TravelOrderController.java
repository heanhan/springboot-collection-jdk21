package com.example.sharding.controller;

import com.example.common.result.ResultBody;
import com.example.sharding.model.dto.OrderPageQueryDto;
import com.example.sharding.model.dto.TravelOrderCreateDto;
import com.example.sharding.model.vo.OrderPageVo;
import com.example.sharding.model.vo.OrderStatisticsVo;
import com.example.sharding.model.vo.RoutePreviewVo;
import com.example.sharding.model.vo.TravelOrderVo;
import com.example.sharding.service.TravelOrderService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 订单接口 —— 分库分表主场景（profile = sharding）
 *
 * <p>调用顺序建议：seed → preview → detail → user → status → page → statistics → group → join/*
 * <br>每调一次就翻一次控制台，把 Logic SQL 与 Actual SQL 对照，比读文档快得多。
 */
@RequestMapping(value = "/api/order")
@RestController
public class TravelOrderController {

    @Resource
    private TravelOrderService travelOrderService;

    /**
     * 创建订单（含明细），返回 ShardingSphere 生成的雪花主键
     */
    @PostMapping("/create")
    public ResultBody<TravelOrderVo> create(@Valid @RequestBody final TravelOrderCreateDto dto) {
        return ResultBody.success(travelOrderService.create(dto));
    }

    /**
     * 批量造演示数据：4 个用户 × 2 条订单，覆盖 4 个分片节点
     */
    @PostMapping("/seed")
    public ResultBody<Map<String, String>> seed() {
        return ResultBody.success(travelOrderService.seedDemoOrders());
    }

    /**
     * 库键 + 表键：预期只产生 1 条 Actual SQL
     */
    @GetMapping("/detail")
    public ResultBody<TravelOrderVo> detail(@RequestParam final Long userId, @RequestParam final Long orderId) {
        return ResultBody.success(travelOrderService.getById(orderId, userId));
    }

    /**
     * 只带分库键
     */
    @GetMapping("/user/{userId}")
    public ResultBody<List<TravelOrderVo>> listByUser(@PathVariable final Long userId) {
        return ResultBody.success(travelOrderService.listByUser(userId));
    }

    /**
     * 不带任何分片键：全路由对照
     */
    @GetMapping("/status/{orderStatus}")
    public ResultBody<List<TravelOrderVo>> listByStatus(@PathVariable final String orderStatus) {
        return ResultBody.success(travelOrderService.listByStatus(orderStatus));
    }

    /**
     * 范围查询（非分片键）：说明「按时间查订单」在分片方案下的代价
     */
    @GetMapping("/range")
    public ResultBody<List<TravelOrderVo>> range(@RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") final LocalDate begin,
                                                 @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") final LocalDate end) {
        return ResultBody.success(travelOrderService.listByTravelDateRange(begin, end));
    }

    /**
     * 跨分片分页
     */
    @PostMapping("/page")
    public ResultBody<OrderPageVo> page(@Valid @RequestBody final OrderPageQueryDto dto) {
        return ResultBody.success(travelOrderService.page(dto));
    }

    /**
     * 带分片键的 COUNT / SUM
     */
    @GetMapping("/statistics")
    public ResultBody<OrderStatisticsVo> statistics(@RequestParam final Long userId) {
        return ResultBody.success(travelOrderService.statisticsByUser(userId));
    }

    /**
     * GROUP BY + ORDER BY 跨分片归并
     */
    @GetMapping("/group")
    public ResultBody<List<OrderStatisticsVo>> group() {
        return ResultBody.success(travelOrderService.groupAmountByUser());
    }

    /**
     * 绑定表 JOIN：订单 + 明细
     */
    @GetMapping("/join/items")
    public ResultBody<List<TravelOrderVo>> joinItems(@RequestParam final Long userId) {
        return ResultBody.success(travelOrderService.listWithItems(userId));
    }

    /**
     * 分片表 JOIN 广播表：订单 + 线路
     */
    @GetMapping("/join/travel")
    public ResultBody<List<TravelOrderVo>> joinTravel(@RequestParam final Long userId) {
        return ResultBody.success(travelOrderService.listWithTravel(userId));
    }

    /**
     * 带分片键的更新
     */
    @PutMapping("/status")
    public ResultBody<TravelOrderVo> updateStatus(@RequestParam final Long userId,
                                                  @RequestParam final Long orderId,
                                                  @RequestParam final String orderStatus) {
        return ResultBody.success(travelOrderService.updateStatus(orderId, userId, orderStatus));
    }

    /**
     * 带分片键的删除（连带明细）
     */
    @DeleteMapping
    public ResultBody<Integer> remove(@RequestParam final Long userId, @RequestParam final Long orderId) {
        return ResultBody.success(travelOrderService.remove(orderId, userId));
    }

    /**
     * 路由预览：用 Java 复算分片结果，便于建立直觉
     */
    @GetMapping("/preview")
    public ResultBody<RoutePreviewVo> preview(@RequestParam final Long userId, @RequestParam final Long orderId) {
        return ResultBody.success(travelOrderService.previewRoute(userId, orderId));
    }
}
