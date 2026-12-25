package com.example.validation.controller;

import com.example.common.result.ResultBody;
import com.example.validation.common.groups.Create;
import com.example.validation.common.groups.Query;
import com.example.validation.common.groups.Update;
import com.example.validation.model.vo.GroupUserVo;
import jakarta.validation.groups.Default;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 场景二：分组校验。
 * <p>
 * 复用同一个 {@link GroupUserVo}，通过 {@code @Validated(分组.class)} 指定本次只校验哪一组注解。
 * 对比 create 与 update：同样传 {@code {"name":"张三"}}，
 * create 通过（id 允许为空），update 会因 id 为空而失败。
 * </p>
 */
@Slf4j
@RequestMapping("/group")
@RestController
public class GroupController {

    /**
     * 新增：只执行 groups=Create 的校验；额外带上 Default 组，使未分组注解（如 age）也生效。
     */
    @PostMapping("/create")
    public ResultBody create(@RequestBody @Validated({Create.class, Default.class}) GroupUserVo vo) {
        log.info("新增分组校验通过：{}", vo);
        return ResultBody.success(vo);
    }

    /**
     * 修改：执行 groups=Update 的校验，此时 id 必填。
     */
    @PostMapping("/update")
    public ResultBody update(@RequestBody @Validated(Update.class) GroupUserVo vo) {
        log.info("修改分组校验通过：{}", vo);
        return ResultBody.success(vo);
    }

    /**
     * 查询：执行 groups=Query 的校验，此时 queryId 必填、name 不校验。
     */
    @PostMapping("/query")
    public ResultBody query(@RequestBody @Validated(Query.class) GroupUserVo vo) {
        log.info("查询分组校验通过：{}", vo);
        return ResultBody.success(vo);
    }
}
