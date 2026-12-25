package com.example.validation.controller;

import com.example.common.result.ResultBody;
import com.example.validation.model.vo.UserVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 场景一：内置约束注解校验（JSON 请求体）。
 * <p>
 * 参数前同时出现 {@code @RequestBody} 与 {@code @Validated}/{@code @Valid} 时，
 * Spring 会用 {@link UserVo} 字段上的内置注解做校验，不通过抛
 * {@code MethodArgumentNotValidException}，由 ValidationExceptionHandle 统一返回错误。
 * 具体每个注解的含义见 {@link UserVo} 字段注释。
 * </p>
 */
@Slf4j
@RequestMapping(value = "/user")
@RestController
public class UserController {

    /**
     * 提交用户信息，触发 UserVo 上的全部内置约束校验。
     * <p>传 {@code {}} 可观察"多字段同时不通过"时错误信息的聚合输出。</p>
     *
     * @param userVo 已通过校验的用户对象
     * @return 统一返回体
     */
    @PostMapping(value = "/validateUserAttribution")
    public ResultBody validateUserAttribution(@RequestBody @Validated UserVo userVo) {
        log.info("内置注解校验通过：{}", userVo);
        return ResultBody.success(userVo);
    }
}
