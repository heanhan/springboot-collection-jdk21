package com.example.validation.controller;

import com.example.common.result.ResultBody;
import com.example.validation.model.vo.OrderVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 场景三：嵌套（级联）校验。
 * <p>
 * {@link OrderVo} 内嵌了 {@code AddressVo} 和 {@code List<OrderItemVo>}，
 * 由于这些字段上标注了 {@code @Valid}，校验会一路深入内部对象/集合元素。
 * </p>
 * <p>示例：把某个 item 的 count 传 0，会命中 {@code OrderItemVo.count} 的 {@code @Min}，
 * 错误信息里 field 形如 {@code items[0].count}，可据此定位到具体第几个元素。</p>
 */
@Slf4j
@RequestMapping("/nested")
@RestController
public class NestedController {

    @PostMapping("/order")
    public ResultBody createOrder(@RequestBody @Validated OrderVo orderVo) {
        log.info("嵌套校验通过：{}", orderVo);
        return ResultBody.success(orderVo);
    }
}
