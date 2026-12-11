package com.example.sharding.service;

import com.example.sharding.model.dto.TravelCommentDto;
import com.example.sharding.model.vo.RoutePreviewVo;
import com.example.sharding.model.vo.TravelCommentVo;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 评价服务 —— 自定义分片算法场景（profile = custom）
 *
 * <p>该场景不依赖内置 MOD，而是走两个自己实现的 SPI：
 * <br>· {@code USER_ID_ABS_MOD_DB}（分库）；
 * <br>· {@code COMMENT_MONTH_TABLE}（按 yyyyMM 分表）。
 */
public interface TravelCommentService {

    /**
     * 新增评价：库由 user_id 决定，表由 comment_date 决定
     */
    TravelCommentVo create(TravelCommentDto dto);

    /**
     * 批量造演示数据，覆盖不同库、不同月份，便于观察范围查询裁剪效果
     */
    Map<String, String> seedDemoComments();

    /**
     * 精准路由：库键 + 表键等值，命中 1 个节点，日志 1 条 Actual SQL
     */
    List<TravelCommentVo> listByUserAndDate(Long userId, LocalDate commentDate);

    /**
     * 范围路由：触发 RangeShardingValue 分支，逐月裁剪出要查的月份表；
     * 同库的多张月表会被合并成一条 UNION ALL，所以「节点数」大于「日志行数」
     */
    List<TravelCommentVo> listByUserAndDateRange(Long userId, LocalDate begin, LocalDate end);

    /**
     * 只带库键：该库全部月份表都要查
     */
    List<TravelCommentVo> listByUser(Long userId);

    /**
     * 无分片键：2 库 × 3 月 = 6 个节点全路由，反面示例
     */
    List<TravelCommentVo> listByTravelId(Long travelId);

    /**
     * 按月聚合平均分，演示「范围条件命中分片键 → 只扫必要分片」
     */
    Double avgScore(Long userId, LocalDate begin, LocalDate end);

    /**
     * 路由预览：复算自定义算法的结果
     */
    RoutePreviewVo previewMonthRoute(Long userId, LocalDate commentDate);
}
