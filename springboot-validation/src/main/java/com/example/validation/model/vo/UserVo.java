package com.example.validation.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.AssertFalse;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Null;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;
import org.hibernate.validator.constraints.Length;
import org.hibernate.validator.constraints.Range;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 基础内置约束注解示范对象。
 * <p>
 * 覆盖 Jakarta Validation 常用内置注解，逐个演示其语义与适用类型：
 * <ul>
 *   <li>{@code @NotNull}：任何类型，值不能为 null</li>
 *   <li>{@code @NotBlank}：仅 CharSequence，不能为 null 且去空格后长度 &gt; 0（常用于必填字符串）</li>
 *   <li>{@code @NotEmpty}：CharSequence/Collection/Map/数组，不能为空（但允许全是空格）</li>
 *   <li>{@code @Size}：大小/长度范围；{@code @Length}：Hibernate 提供的字符串长度范围</li>
 *   <li>{@code @Min}/{@code @Max}/{@code @Range}：数值范围；{@code @Positive}/{@code @PositiveOrZero}：正数</li>
 *   <li>{@code @DecimalMin}/{@code @DecimalMax}/{@code @Digits}：高精度小数（BigDecimal）</li>
 *   <li>{@code @Email}/{@code @Pattern}：字符串格式</li>
 *   <li>{@code @Past}/{@code @Future}：时间；{@code @AssertTrue}/{@code @AssertFalse}：布尔断言；{@code @Null}：必须为空</li>
 * </ul>
 * message 中的 {@code {min}}、{@code {value}} 等是 Bean Validation 的消息表达式（EL）插值，
 * 会自动替换为注解属性值，属于校验框架能力，与配置文件的占位符无关。
 * </p>
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Accessors(chain = true)
public class UserVo {

    /** 必填字符串用 @NotBlank；@Size 演示消息插值：{min}、{max} 会被替换为 2、20 */
    @NotBlank(message = "用户姓名不能为空")
    @Size(min = 2, max = 20, message = "姓名长度必须在 {min} 到 {max} 个字符之间")
    private String name;

    /** @Length 是 Hibernate Validator 扩展，仅作用于字符串 */
    @NotBlank(message = "密码不能为空")
    @Length(min = 6, max = 32, message = "密码长度必须在 {min} 到 {max} 之间")
    private String password;

    /** 数值范围：@Min/@Max 适用任意数值类型 */
    @NotNull(message = "年龄不能为空")
    @Min(value = 0, message = "年龄不能小于0岁")
    @Max(value = 150, message = "年龄不应超过150岁")
    private Integer age;

    /** 手机号：这里用 @Pattern，也可用自定义的 @PhoneNumber（见 CustomUserVo） */
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    /** @Email 只在非空时校验格式，需必填时叠加 @NotNull/@NotBlank */
    @NotBlank(message = "Email不能为空")
    @Email(message = "Email格式不正确")
    private String email;

    /** 布尔断言：要求该值必须为 false（如某些状态位入参约束） */
    @AssertFalse(message = "sex 传参必须是 false")
    private Boolean sex;

    /** 集合/数组/Map 非空用 @NotEmpty（不能为 null 且至少一个元素） */
    @NotEmpty(message = "爱好集合不能为空")
    private List<String> hobby;

    /** @Range 是 Hibernate 扩展：闭区间数值校验 */
    @Range(min = 1, max = 100, message = "积分必须在 {min} 到 {max} 之间")
    private Integer score;

    /** @Positive 严格大于 0；@PositiveOrZero 允许 0 */
    @Positive(message = "订单数量必须为正数")
    private Integer quantity;

    /** @DecimalMin/@DecimalMax/@Digits 常用于金额（BigDecimal）：整数位最多 8 位、小数位最多 2 位 */
    @DecimalMin(value = "0.00", message = "金额不能为负")
    @Digits(integer = 8, fraction = 2, message = "金额整数位最多 8 位、小数位最多 2 位")
    private BigDecimal balance;

    /** @Null：要求字段必须为空，常用于新增接口禁止客户端传 id */
    @Null(message = "新增时 id 必须为空，由服务端生成")
    private Long id;

    /** 时间断言：@Past 必须早于当前时间 */
    @Past(message = "创建时间必须早于当前时间")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    /** 时间断言：@Future 必须晚于当前时间 */
    @Future(message = "过期时间必须晚于当前时间")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime expireTime;

    /** @AssertTrue：布尔断言，要求为 true，常用于"同意协议" */
    @AssertTrue(message = "必须同意用户协议")
    private Boolean agreed;
}
