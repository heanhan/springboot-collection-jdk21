package com.example.validation.controller;

import com.example.common.result.ResultBody;
import com.example.validation.service.UserService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 场景六：Service 方法级校验（非 Controller 层）。
 * <p>
 * 这里的 query 参数<b>本身不加任何约束注解</b>，真正的校验发生在
 * {@link UserService#updateNickName} 内部——该类标注了 {@code @Validated}，
 * 方法参数上有约束注解。当把非法值透传给 Service 时，由 Spring AOP 触发校验并抛出
 * {@code ConstraintViolationException}，说明校验能力可以下沉到任意 Bean 方法，
 * 适合非 Web 入口（如定时任务、消息消费）复用同一套规则。
 * </p>
 */
@Slf4j
@RequestMapping("/method")
@RestController
public class MethodValidationController {

    @Resource
    private UserService userService;

    /**
     * 转调带方法级校验的 Service。
     * <p>传 {@code userId=0} 或 {@code nickName=} 空，观察 Service 层校验触发的错误返回。</p>
     */
    @GetMapping("/update-nickname")
    public ResultBody updateNickName(@RequestParam(required = false) Long userId,
                                     @RequestParam(required = false) String nickName) {
        log.info("进入 Controller（本身不校验），透传给 Service：userId={}, nickName={}", userId, nickName);
        String result = userService.updateNickName(userId, nickName);
        return ResultBody.success(result);
    }
}
