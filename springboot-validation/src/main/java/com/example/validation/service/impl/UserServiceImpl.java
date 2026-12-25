package com.example.validation.service.impl;

import com.example.validation.service.UserService;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

/**
 * {@link UserService} 实现，演示方法级参数校验。
 * <p>
 * 类上的 {@code @Validated} 会让 Spring 为该 Bean 生成校验代理，
 * 调用 {@link #updateNickName} 时先校验方法参数，任一约束不满足即抛
 * {@code ConstraintViolationException}（被全局的 ValidationExceptionHandle 统一转成 ResultBody）。
 * </p>
 * <p>
 * 注意：约束注解应声明在实际被代理、被调用的方法上（此处 CGLIB 代理实现类，故写在实现方法参数）。
 * </p>
 */
@Slf4j
@Service
@Validated
public class UserServiceImpl implements UserService {

    @Override
    public String updateNickName(
            @NotNull(message = "用户id不能为空")
            @Min(value = 1, message = "用户id必须大于0") Long userId,
            @NotBlank(message = "昵称不能为空")
            @Size(max = 16, message = "昵称长度不能超过16") String nickName) {
        log.info("方法级校验通过，userId={}, nickName={}", userId, nickName);
        return "已将用户 " + userId + " 的昵称更新为 " + nickName;
    }
}
