package com.example.validation.service;

/**
 * 方法级参数校验示范服务接口。
 * <p>
 * 校验不只发生在 Controller 的 {@code @RequestBody} 上，Spring 还能对任意 Bean 的方法入参做校验：
 * 只要类上标注 {@code @Validated}，方法参数上的约束注解就会被 AOP 拦截校验，
 * 不通过时抛出 {@code ConstraintViolationException}。该能力由 starter-validation 自动配置的
 * {@code MethodValidationPostProcessor} 提供。
 * </p>
 */
public interface UserService {

    /**
     * 修改用户昵称。校验规则见实现类方法参数注解。
     *
     * @param userId 用户 id
     * @param nickName 新昵称
     * @return 处理结果描述
     */
    String updateNickName(Long userId, String nickName);
}
