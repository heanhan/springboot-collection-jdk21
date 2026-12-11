package com.example.sharding.controller;

import com.example.common.result.ResultBody;
import com.example.sharding.model.dto.TravelDto;
import com.example.sharding.model.vo.TravelVo;
import com.example.sharding.service.TravelService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 旅游产品接口 —— 广播表（profile = sharding）
 *
 * <p>每个接口的日志都会显示「同一条 SQL 下发到 ds_0 与 ds_1」，这是理解广播表最直观的方式。
 */
@RequestMapping(value = "/api/travel")
@RestController
public class TravelController {

    @Resource
    private TravelService travelService;

    /**
     * 新增产品（主键由应用侧雪花算法生成）
     */
    @PostMapping("/save")
    public ResultBody<TravelVo> save(@Valid @RequestBody final TravelDto dto) {
        return ResultBody.success(travelService.save(dto));
    }

    /**
     * 修改产品：写操作会广播到所有分片
     */
    @PutMapping("/update")
    public ResultBody<TravelVo> update(@Valid @RequestBody final TravelDto dto) {
        return ResultBody.success(travelService.update(dto));
    }

    /**
     * 查询全部产品
     */
    @GetMapping("/list")
    public ResultBody<List<TravelVo>> list() {
        return ResultBody.success(travelService.listAll());
    }

    /**
     * 按 ID 查询
     */
    @GetMapping("/{id}")
    public ResultBody<TravelVo> getById(@PathVariable final Long id) {
        return ResultBody.success(travelService.getById(id));
    }

    /**
     * 统计条数
     */
    @GetMapping("/count")
    public ResultBody<Long> count() {
        return ResultBody.success(travelService.count());
    }

    /**
     * 灌入演示线路（固定 ID 1/2/3，幂等）。订单种子数据与 join/travel 接口依赖本方法，建议最先调用
     */
    @PostMapping("/seed")
    public ResultBody<List<TravelVo>> seed() {
        return ResultBody.success(travelService.seedDemoTravels());
    }

    /**
     * 删除产品
     */
    @DeleteMapping("/{id}")
    public ResultBody<Void> remove(@PathVariable final Long id) {
        travelService.remove(id);
        return ResultBody.success();
    }
}
