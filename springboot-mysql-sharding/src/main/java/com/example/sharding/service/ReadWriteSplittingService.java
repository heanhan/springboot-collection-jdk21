package com.example.sharding.service;

import com.example.sharding.model.dto.TravelOrderCreateDto;
import com.example.sharding.model.vo.TravelOrderVo;

import java.util.List;
import java.util.Map;

/**
 * 读写分离服务 —— profile = readwrite
 *
 * <p>规则文件把 {@code travel_rw} 数据源组声明为「1 写 rw_master + 2 读 rw_slave_0 / rw_slave_1」，
 * 负载均衡算法 ROUND_ROBIN。本服务的每个方法都对应一种路由结果，务必配合日志观察 {@code Actual SQL} 的数据源名。
 *
 * <p><b>关于演示数据的重要前提</b>：本案例的三个库是<b>各自独立</b>的 MySQL 库，没有配置主从复制，
 * 所以写入主库的数据不会自动出现在从库。为了让「读落到不同从库」肉眼可见，
 * 建表脚本之后还要执行 {@code sql/02-seed-readwrite.sql}，
 * 它往主库和两个从库分别插入 {@code remark} 标记了来源的行（master / slave-0 / slave-1）。
 * 这样同一个读接口连续调用，返回的 remark 就会在 slave-0 / slave-1 之间轮转，直接证明负载均衡生效。
 * 真实环境里从库数据由 binlog 复制而来，读到的内容与主库一致，代价是「主从延迟导致的读不到最新数据」。
 */
public interface ReadWriteSplittingService {

    /**
     * 写操作：无论负载均衡如何，INSERT/UPDATE/DELETE 固定下发到 rw_master
     */
    TravelOrderVo create(TravelOrderCreateDto dto);

    /**
     * 事务外连续两次查询：ROUND_ROBIN 让两次分别落到两个从库（看 remark 与日志数据源名）
     */
    List<TravelOrderVo> readTwiceWithoutTransaction();

    /**
     * 事务内查询：{@code transactionalReadQueryStrategy=PRIMARY} 生效，SELECT 回到主库，规避主从延迟
     */
    List<TravelOrderVo> readInsideTransaction();

    /**
     * Hint 强制走主库：{@code HintManager.setWriteRouteOnly()}，用于「刚写完立刻读」的业务
     */
    List<TravelOrderVo> readWithWriteRouteOnly();

    /**
     * 三种事务读策略的差异说明（PRIMARY / FIXED / DYNAMIC）
     */
    Map<String, String> transactionalStrategyComparison();
}
