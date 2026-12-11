package com.example.sharding.controller;

import com.example.common.result.ResultBody;
import com.example.sharding.model.dto.TravelOrderCreateDto;
import com.example.sharding.model.vo.TravelOrderVo;
import com.example.sharding.service.ReadWriteSplittingService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 读写分离接口（profile = readwrite）
 *
 * <p>执行本组接口前请先跑 {@code src/main/resources/sql/02-seed-readwrite.sql}：
 * 该脚本给主库与两个从库分别插入 remark 标记来源的数据，否则「读落到哪个库」只能从日志判断。
 */
@RequestMapping(value = "/api/readwrite")
@RestController
public class ReadWriteSplittingController {

    @Resource
    private ReadWriteSplittingService readWriteSplittingService;

    /**
     * 写操作：固定路由到 rw_master（1 行 Logic + 1 行 Actual）
     *
     * <p>返回的 id 来自 {@code t_travel_order} 的物理自增列，不是雪花 ID，见 sql/01-schema.sql 场景三的注释。
     */
    @PostMapping("/create")
    public ResultBody<TravelOrderVo> create(@RequestBody final TravelOrderCreateDto dto) {
        return ResultBody.success(readWriteSplittingService.create(dto));
    }

    /**
     * 事务外连续两次读：观察 ROUND_ROBIN 在两个从库之间轮转
     *
     * <p>实测日志是 1 行 Logic + 2 行 Actual，依次命中 {@code rw_slave_0}、{@code rw_slave_1}；
     * 出参的 remark 来自 02-seed-readwrite.sql，能直接印证两条读语句落在不同的物理库。
     */
    @GetMapping("/read-twice")
    public ResultBody<List<TravelOrderVo>> readTwice() {
        return ResultBody.success(readWriteSplittingService.readTwiceWithoutTransaction());
    }

    /**
     * 事务内读：PRIMARY 策略使其回到主库（1 行 Logic + 1 行 Actual，数据源是 rw_master）
     */
    @GetMapping("/read-in-transaction")
    public ResultBody<List<TravelOrderVo>> readInTransaction() {
        return ResultBody.success(readWriteSplittingService.readInsideTransaction());
    }

    /**
     * Hint 强制主库读：写后立即读的标准做法（1 行 Logic + 1 行 Actual，数据源是 rw_master）
     */
    @GetMapping("/read-force-master")
    public ResultBody<List<TravelOrderVo>> readForceMaster() {
        return ResultBody.success(readWriteSplittingService.readWithWriteRouteOnly());
    }

    /**
     * 三种事务读策略对比说明
     *
     * <p>纯内存 Map 拼装，不碰数据库，所以日志里 0 行 Logic / 0 行 Actual。
     */
    @GetMapping("/strategy-comparison")
    public ResultBody<Map<String, String>> strategyComparison() {
        return ResultBody.success(readWriteSplittingService.transactionalStrategyComparison());
    }
}
