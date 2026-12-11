package com.example.sharding.controller;

import com.example.common.result.ResultBody;
import com.example.sharding.model.vo.HintDemoVo;
import com.example.sharding.model.vo.TravelRouteLogVo;
import com.example.sharding.service.TravelRouteLogService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Hint 分片接口 —— 演示「SQL 里没有分片键，路由靠代码指定」（profile = sharding）
 *
 * <p>前提：t_travel_route_log 在规则文件中的库、表策略都是 {@code hint}，
 * 标准策略（MOD + 分片列）的表即使设置 HintManager 也不会生效。
 */
@RequestMapping(value = "/api/route-log")
@RestController
public class TravelRouteLogController {

    @Resource
    private TravelRouteLogService travelRouteLogService;

    /**
     * 同时指定库与表：写入 + 读回各 1 条 SQL
     *
     * @param databaseName 目标数据源名，如 ds_0 / ds_1
     * @param tableIndex   目标分表下标，如 0 / 1
     */
    @PostMapping("/precise")
    public ResultBody<HintDemoVo> precise(@RequestParam final String traceId,
                                         @RequestParam final String logContent,
                                         @RequestParam final String databaseName,
                                         @RequestParam final String tableIndex) {
        return ResultBody.success(travelRouteLogService.routeByDatabaseAndTable(traceId, logContent, databaseName, tableIndex));
    }

    /**
     * 仅指定库：该库下全部分表都会执行
     */
    @PostMapping("/database-only")
    public ResultBody<HintDemoVo> databaseOnly(@RequestParam final String traceId,
                                              @RequestParam final String logContent,
                                              @RequestParam final String databaseName) {
        return ResultBody.success(travelRouteLogService.routeByDatabaseOnly(traceId, logContent, databaseName));
    }

    /**
     * 对照组：不设置 Hint 查询同一 traceId
     */
    @GetMapping("/list")
    public ResultBody<List<TravelRouteLogVo>> listWithoutHint(@RequestParam final String traceId) {
        return ResultBody.success(travelRouteLogService.listWithoutHint(traceId));
    }
}
