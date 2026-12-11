package com.example.sharding.controller;

import com.example.common.result.ResultBody;
import com.example.sharding.model.dto.TravelCommentDto;
import com.example.sharding.model.vo.RoutePreviewVo;
import com.example.sharding.model.vo.TravelCommentVo;
import com.example.sharding.service.TravelCommentService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 评价接口 —— 自定义分片算法场景（profile = custom）
 *
 * <p>分库用自定义 {@code USER_ID_ABS_MOD_DB}，分表用自定义 {@code COMMENT_MONTH_TABLE}。
 * 建议在 IDE 里给两个算法类的 {@code doSharding} 打断点，调用本组接口即可看到
 * 精确分片与范围分片分别在什么时机被调用。
 */
@RequestMapping(value = "/api/comment")
@RestController
public class TravelCommentController {

    @Resource
    private TravelCommentService travelCommentService;

    /**
     * 新增评价
     */
    @PostMapping("/create")
    public ResultBody<TravelCommentVo> create(@Valid @RequestBody final TravelCommentDto dto) {
        return ResultBody.success(travelCommentService.create(dto));
    }

    /**
     * 批量造演示数据（3 个用户 × 3 个月，共 9 行）
     *
     * <p>⚠️ 本接口<b>不是幂等</b>的：主键走雪花算法，重复调用会再插 9 行（对比
     * {@code POST /api/travel/seed} 用固定 ID 1/2/3 实现的幂等写法，见 TravelServiceImpl）。
     * 造数后如需回到干净状态，直连物理库按 content 前缀删除即可。
     */
    @PostMapping("/seed")
    public ResultBody<Map<String, String>> seed() {
        return ResultBody.success(travelCommentService.seedDemoComments());
    }

    /**
     * 库键 + 表键等值：精准命中 1 个节点 → 日志 1 行 Actual
     */
    @GetMapping("/precise")
    public ResultBody<List<TravelCommentVo>> precise(@RequestParam final Long userId,
                                                     @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") final LocalDate date) {
        return ResultBody.success(travelCommentService.listByUserAndDate(userId, date));
    }

    /**
     * 范围查询：按月裁剪节点。跨两个月 → 2 节点，同库合并成 1 行 UNION ALL
     */
    @GetMapping("/range")
    public ResultBody<List<TravelCommentVo>> range(@RequestParam final Long userId,
                                                   @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") final LocalDate begin,
                                                   @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") final LocalDate end) {
        return ResultBody.success(travelCommentService.listByUserAndDateRange(userId, begin, end));
    }

    /**
     * 只带库键：同库 3 张月表全命中，仍合并成 1 行（docs §9.3）
     */
    @GetMapping("/user/{userId}")
    public ResultBody<List<TravelCommentVo>> listByUser(@PathVariable final Long userId) {
        return ResultBody.success(travelCommentService.listByUser(userId));
    }

    /**
     * 无分片键：2 库 × 3 表 = 6 个节点全路由，日志按库分 2 行 UNION ALL
     */
    @GetMapping("/travel/{travelId}")
    public ResultBody<List<TravelCommentVo>> listByTravel(@PathVariable final Long travelId) {
        return ResultBody.success(travelCommentService.listByTravelId(travelId));
    }

    /**
     * 按月平均分：3 个节点合并成 1 行，改写时补 COUNT / SUM 派生列，归并层还原加权平均（不是各片均值再平均）
     */
    @GetMapping("/avg-score")
    public ResultBody<Double> avgScore(@RequestParam final Long userId,
                                       @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") final LocalDate begin,
                                       @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") final LocalDate end) {
        return ResultBody.success(travelCommentService.avgScore(userId, begin, end));
    }

    /**
     * 路由预览：在应用侧复算自定义算法的落点，<b>不经过驱动</b>，所以日志里没有任何 SQL
     */
    @GetMapping("/preview")
    public ResultBody<RoutePreviewVo> preview(@RequestParam final Long userId,
                                             @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") final LocalDate date) {
        return ResultBody.success(travelCommentService.previewMonthRoute(userId, date));
    }
}
