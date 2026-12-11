package com.example.sharding.controller;

import com.example.common.result.ResultBody;
import com.example.sharding.model.dto.TravelOrderCreateDto;
import com.example.sharding.model.vo.ShadowVerifyVo;
import com.example.sharding.model.vo.TravelOrderVo;
import com.example.sharding.service.ShadowDatabaseService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 影子库接口（profile = shadow）
 *
 * <p>典型验证流程（{@code userId} 与 {@code stressTag} 都是必传 query 参数，缺一个直接 400）：
 * <br>1）{@code POST /api/shadow/create?userId=9001&stressTag=0} 写一条正常数据 → 1 行 Logic + 1 行 Actual，数据源 {@code ds_prod}；
 * <br>2）{@code POST /api/shadow/create?userId=9001&stressTag=1} 写一条压测数据 → 1 行 Logic + 1 行 Actual，数据源 <b>{@code ds_shadow}</b>（表名不变）；
 * <br>3）{@code GET /api/shadow/list} 只看到第 1 条（SELECT 不参与判定，永远走生产库）→ 1 行 Logic + 1 行 Actual；
 * <br>4）{@code GET /api/shadow/verify} 直连两个物理库数行数，影子库多了 1 行 → 影子路由生效；
 * 该接口走 DriverManager，<b>不产生任何 Logic / Actual 日志行</b>，这本身就是「直连取证」的自证。
 * <br>实测记录见 docs/shardingsphere-learning-guide.md §17.2、§17.3。
 */
@RequestMapping(value = "/api/shadow")
@RestController
public class ShadowController {

    @Resource
    private ShadowDatabaseService shadowDatabaseService;

    /**
     * 写入订单，stress_tag 命中影子算法的 value 时整条 INSERT 切到影子库
     *
     * <p>query 参数覆盖请求体里的同名字段，方便用 curl 直接切换流量类型；
     * {@code travel_id} / {@code travel_date} 在 DDL 里是 NOT NULL，仍需在请求体中给出。
     */
    @PostMapping("/create")
    public ResultBody<TravelOrderVo> create(@RequestParam final Long userId,
                                            @RequestParam final String stressTag,
                                            @RequestBody final TravelOrderCreateDto dto) {
        dto.setUserId(userId);
        dto.setStressTag(stressTag);
        return ResultBody.success(shadowDatabaseService.createOrder(dto));
    }

    /**
     * 查询订单：只能看到生产库数据，影子库里的压测行从应用侧不可见
     */
    @GetMapping("/list")
    public ResultBody<List<TravelOrderVo>> list() {
        return ResultBody.success(shadowDatabaseService.listFromProduction());
    }

    /**
     * 直连物理库验证行数分布（绕开驱动，因此日志里没有 SQL）
     */
    @GetMapping("/verify")
    public ResultBody<ShadowVerifyVo> verify() {
        return ResultBody.success(shadowDatabaseService.verifyPhysicalDatabases());
    }
}
