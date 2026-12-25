package com.example.validation.model.vo;

import com.example.validation.common.constraint.PasswordMatch;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 类级跨字段校验示范对象 —— 注册表单。
 * <p>
 * {@code @PasswordMatch} 作用在类上（见注解的 {@code @Target(TYPE)}），
 * 校验器拿到整个 RegisterVo，比较 password 与 confirmPassword 两个字段是否一致。
 * 这是"字段间存在依赖关系"时唯一可行的校验方式（字段级注解无法访问其它字段）。
 * </p>
 */
@Data
@Accessors(chain = true)
@PasswordMatch(passwordField = "password", matchingField = "confirmPassword")
public class RegisterVo {

    @NotBlank(message = "用户名不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度需在 6-32 之间")
    private String password;

    /** 确认密码：需与 password 相同，由类级 @PasswordMatch 校验 */
    @NotBlank(message = "确认密码不能为空")
    private String confirmPassword;
}
