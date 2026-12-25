package com.example.validation.controller;

import com.example.common.result.ResultBody;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 场景四：单个方法参数（{@code @RequestParam}/{@code @PathVariable}）校验。
 * <p>
 * 校验零散的 query/path 参数时，无法用 {@code @RequestBody @Valid}，
 * 做法是<b>在 Controller 类上加 {@code @Validated}</b>，再在具体参数上直接标注约束注解。
 * 不通过时抛出的是 {@code ConstraintViolationException}（而非 MethodArgumentNotValidException），
 * 同样由 ValidationExceptionHandle 统一处理。
 * </p>
 */
@Slf4j
@Validated
@RequestMapping("/param")
@RestController
public class ParamController {

    /**
     * 分页查询：页码、每页大小作为 query 参数直接校验。
     *
     * @param pageNum  页码，从 1 起
     * @param pageSize 每页条数，1-100
     */
    @GetMapping("/page")
    public ResultBody page(@RequestParam
                           @NotNull(message = "页码不能为空")
                           @Min(value = 1, message = "页码最小为1") Integer pageNum,
                           @RequestParam
                           @Min(value = 1, message = "每页至少1条")
                           @Max(value = 100, message = "每页最多100条") Integer pageSize) {
        log.info("分页参数校验通过：pageNum={}, pageSize={}", pageNum, pageSize);
        return ResultBody.success("pageNum=" + pageNum + ", pageSize=" + pageSize);
    }

    /**
     * 路径变量校验：id 必须是数字。
     */
    @GetMapping("/user/{id}")
    public ResultBody getUser(@PathVariable("id")
                              @Pattern(regexp = "^\\d+$", message = "用户id必须是纯数字") String id) {
        return ResultBody.success(id);
    }

    /**
     * 邮箱格式校验（query 参数）。
     */
    @GetMapping("/exists-email")
    public ResultBody existsEmail(@RequestParam
                                  @NotBlank(message = "邮箱不能为空")
                                  @Email(message = "邮箱格式不正确") String email) {
        return ResultBody.success(email);
    }
}
