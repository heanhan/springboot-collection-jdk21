package com.example.validation.controller;

import com.example.common.result.ResultBody;
import com.example.validation.model.vo.CustomUserVo;
import com.example.validation.model.vo.RegisterVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 场景五：自定义校验注解。
 * <p>
 * 展示 {@code common/constraint} 下自定义注解的用法：
 * <ul>
 *   <li>字段级：{@code @Chinese}（姓名中文）、{@code @PhoneNumber}（手机号）、{@code @EnumValue}（枚举取值）</li>
 *   <li>类级：{@code @PasswordMatch}（两次密码一致，跨字段校验）</li>
 * </ul>
 * </p>
 */
@Slf4j
@RequestMapping("/custom")
@RestController
public class CustomConstraintController {

    /**
     * 自定义字段级注解：中文姓名 + 手机号 + 枚举性别。
     */
    @PostMapping("/user")
    public ResultBody customUser(@RequestBody @Validated CustomUserVo vo) {
        log.info("自定义字段校验通过：{}", vo);
        return ResultBody.success(vo);
    }

    /**
     * 类级跨字段注解：注册时 password 与 confirmPassword 必须一致。
     */
    @PostMapping("/register")
    public ResultBody register(@RequestBody @Validated RegisterVo vo) {
        log.info("跨字段校验通过：{}", vo);
        return ResultBody.success(vo.getUsername());
    }
}
