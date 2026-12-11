package com.example.sharding.service;

import com.example.sharding.model.dto.TravelOrderCreateDto;
import com.example.sharding.model.vo.ShadowVerifyVo;
import com.example.sharding.model.vo.TravelOrderVo;

import java.util.List;

/**
 * 影子库服务 —— profile = shadow
 *
 * <p>影子库解决的是「压测流量不能污染生产数据」：压测脚本无需改 SQL，只要在数据里打一个标记
 * （本案例用 {@code stress_tag} 列，由 VALUE_MATCH 影子算法识别），写入就会被整库导向影子库；
 * 查询则始终落在生产库，所以影子库里的压测数据从应用侧「看不见」，这正是它存在的意义。
 *
 * <p>5.5.x 只保留了影子<b>库</b>能力（{@code !SHADOW} 的 {@code dataSources} 段），
 * 早期「影子表」（同库内加 {@code _shadow} 后缀表）的配置方式已移除，网上大量旧教程在这点是过时的。
 */
public interface ShadowDatabaseService {

    /**
     * 按 stressTag 写入订单：{@code "1"} 命中影子算法 → 写影子库，其他值 → 写生产库
     */
    TravelOrderVo createOrder(TravelOrderCreateDto dto);

    /**
     * 查询订单：SELECT 不受影子算法影响，始终读生产库
     */
    List<TravelOrderVo> listFromProduction();

    /**
     * 绕过分片驱动直连两个物理库统计行数，证明压测数据确实落在了影子库
     */
    ShadowVerifyVo verifyPhysicalDatabases();
}
